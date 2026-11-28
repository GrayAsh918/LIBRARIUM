package com.librarium.app.data.remote

import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueSource
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.SeriesCatalogueStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * Official FantLab API adapter (v0.9, public search/read endpoints; no key).
 * Search works, then load a limited number of extended cards to obtain editions/series metadata.
 */
class FantLabProvider(
    client: OkHttpClient,
    private val json: Json,
    private val baseUrl: String = DEFAULT_BASE_URL,
) : BookSearchProvider, SeriesCatalogueSource {

    override val provider: ExternalProvider = ExternalProvider.FANTLAB
    override val timeoutMillis: Long = 20_000

    private val http = HttpTextClient(client)

    override suspend fun search(query: String, page: Int): ProviderSearchOutcome {
        val normalized = query.trim()
        if (normalized.isEmpty()) return ProviderSearchOutcome(provider, SearchProviderStatus.EMPTY)
        return withContext(Dispatchers.IO) {
            try {
                val response = http.get(
                    url = buildUrl(
                        "search-works",
                        listOf(
                            "q" to normalized,
                            "page" to (page + 1).toString(),
                            "onlymatches" to "0",
                        ),
                    ),
                    userAgent = USER_AGENT,
                )
                if (!response.isSuccessful) {
                    return@withContext httpFailure(provider, response.code, "fantlab http ${response.code}")
                }
                val parsed = try {
                    json.decodeFromString(FantLabSearchResponse.serializer(), response.body.orEmpty())
                } catch (exception: Exception) {
                    return@withContext httpFailure(
                        provider,
                        response.code,
                        "fantlab search parse: ${exception::class.java.simpleName}",
                    )
                }
                if (!parsed.error.isNullOrBlank()) {
                    return@withContext httpFailure(provider, response.code, "fantlab error")
                }
                val candidates = candidates(parsed.matches)
                if (candidates.isEmpty()) {
                    return@withContext ProviderSearchOutcome(provider, SearchProviderStatus.EMPTY)
                }
                val books = mutableListOf<CatalogueBook>()
                var technical: String? = null
                for (match in candidates.take(MAX_WORKS)) {
                    books += loadMatch(match) { technical = it }
                }
                val unique = books.distinctBy { it.externalId }
                val primaryTitles = unique
                    .filter { it.workType != com.librarium.app.domain.model.WorkType.STORY_COLLECTION }
                    .map { normalizeForMatch(it.title) }
                    .toSet()
                val filtered = unique.filterNot {
                    it.workType == com.librarium.app.domain.model.WorkType.STORY_COLLECTION &&
                        normalizeForMatch(it.title) in primaryTitles
                }
                val total = parsed.total.intValue() ?: parsed.totalFound.intValue() ?: 0
                ProviderSearchOutcome(
                    provider = provider,
                    status = if (filtered.isEmpty()) SearchProviderStatus.EMPTY else SearchProviderStatus.SUCCESS,
                    books = filtered,
                    hasMore = total > (page + 1) * PAGE_SIZE,
                    technicalMessage = technical,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                unexpectedFailure(provider, throwable)
            }
        }
    }

    private suspend fun loadMatch(
        match: FantLabSearchMatch,
        technicalSink: (String) -> Unit,
    ): List<CatalogueBook> {
        val workId = match.workId.intValue() ?: return emptyList()
        val entity = loadWork(workId)
        if (entity == null) {
            technicalSink("work $workId extended unavailable")
            return fallback(match)
        }
        if (FantLabMapper.isCycle(entity) || match.typeLabel.equals("цикл", ignoreCase = true)) {
            return expandCycle(match, entity, workId)
        }
        if (FantLabMapper.mapWorkType(entity) == null) return emptyList()
        val editions = FantLabMapper.editions(entity)
        return listOfNotNull(
            FantLabMapper.book(
                match = match,
                entity = entity,
                editions = editions,
                parentCycles = FantLabMapper.parentCycles(entity),
            ),
        )
    }

    private suspend fun expandCycle(
        match: FantLabSearchMatch,
        cycle: FantLabWork,
        cycleId: Int,
    ): List<CatalogueBook> {
        val children = cycle.children
            .filter { FantLabMapper.isLiteraryChild(it) && !it.workName.isNullOrBlank() }
            .filter { it.hasChildren.intValue() != 1 }
            .filter { (it.deep.intValue() ?: 1) <= MAX_CYCLE_DEPTH }
            .distinctBy { it.workId.intValue() }
            .sortedWith(
                compareBy(
                    { it.workYear.intValue() ?: Int.MAX_VALUE },
                    { it.workName.orEmpty() },
                ),
            )
            .take(MAX_CYCLE_CHILDREN)
        val result = mutableListOf<CatalogueBook>()
        children.forEachIndexed { index, child ->
            val childId = child.workId.intValue() ?: return@forEachIndexed
            val childEntity = if (index < MAX_CHILD_EXTENDED) loadWork(childId) else null
            val editions = childEntity?.let(FantLabMapper::editions).orEmpty()
            FantLabMapper.childBook(
                child = child,
                cycle = cycle,
                cycleId = cycleId,
                position = index + 1,
                editions = editions,
                coverUrl = childEntity?.image ?: childEntity?.imagePreview,
            )?.let(result::add)
        }
        return result.ifEmpty { fallback(match) }
    }

    private fun fallback(match: FantLabSearchMatch): List<CatalogueBook> {
        if (match.typeLabel.equals("цикл", ignoreCase = true)) return emptyList()
        val id = match.workId.intValue() ?: return emptyList()
        val title = FantLabMapper.clean(match.rusname)
            ?: FantLabMapper.clean(match.name)
            ?: return emptyList()
        val authors = (match.allAuthorsRussian ?: match.allAuthorsOriginal)
            ?.split(',')?.mapNotNull(FantLabMapper::clean)?.filter { it.isNotBlank() }.orEmpty()
        val type = FantLabMapper.mapWorkType(match.typeLabel) ?: return emptyList()
        return listOf(
            CatalogueBook(
                provider = provider,
                externalId = "work:$id",
                title = title,
                subtitle = null,
                authors = authors,
                description = null,
                publishedYear = match.year.intValue()?.takeIf { it > 0 },
                languageCode = null,
                pageCount = null,
                publisher = null,
                isbn10 = null,
                isbn13 = null,
                coverUrl = null,
                sources = listOf(
                    CatalogueSource(provider, "work:$id", "https://fantlab.ru/work$id"),
                ),
                originalTitle = FantLabMapper.clean(match.name)?.takeIf { !it.equals(title, true) },
                altTitles = listOfNotNull(FantLabMapper.clean(match.altname)),
                workType = type,
            ),
        )
    }

    private suspend fun loadWork(workId: Int): FantLabWork? {
        return try {
            val response = http.get(
                url = buildUrl("work/$workId/extended", emptyList()),
                userAgent = USER_AGENT,
            )
            if (!response.isSuccessful) {
                null
            } else {
                runCatching {
                    json.decodeFromString(FantLabWork.serializer(), response.body.orEmpty())
                }.getOrNull()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            null
        }
    }

    private fun candidates(matches: List<FantLabSearchMatch>): List<FantLabSearchMatch> {
        val filtered = matches.filter(FantLabMapper::isSearchCandidate)
        val novelTitles = filtered
            .filter { it.typeLabel.equals("роман", ignoreCase = true) }
            .mapNotNull { normalizeForMatch(it.rusname ?: it.name.orEmpty()) }
            .toSet()
        return filtered.filterNot { match ->
            match.typeLabel.equals("роман-эпопея", ignoreCase = true) &&
                normalizeForMatch(match.rusname ?: match.name.orEmpty()) in novelTitles
        }
    }

    private fun buildUrl(path: String, params: List<Pair<String, String>>): HttpUrl {
        val builder = (baseUrl.trimEnd('/') + "/").toHttpUrl().newBuilder()
        path.split('/').filter { it.isNotBlank() }.forEach { builder.addPathSegment(it) }
        params.forEach { (name, value) -> builder.addQueryParameter(name, value) }
        return builder.build()
    }

    override suspend fun fetchCycle(cycleId: Int): FantLabCycleResult? = withContext(Dispatchers.IO) {
        try {
            val cycle = loadWork(cycleId)
                ?: return@withContext FantLabCycleResult(
                    cycleId = cycleId,
                    title = null,
                    originalTitle = null,
                    authors = "",
                    items = emptyList(),
                    complete = false,
                    technicalMessage = "cycle card unavailable",
                )
            val ordered = cycle.children
                .filter(::isCompositionItem)
                .distinctBy { it.workId.intValue() }
            if (ordered.isEmpty()) {
                return@withContext FantLabCycleResult(
                    cycleId = cycleId,
                    title = FantLabMapper.clean(cycle.workName),
                    originalTitle = FantLabMapper.clean(cycle.originalName),
                    authors = cycle.authors.mapNotNull { FantLabMapper.clean(it.name) }.joinToString(", "),
                    items = emptyList(),
                    complete = false,
                    technicalMessage = "empty cycle composition",
                )
            }
            val mini = loadMiniCards(ordered.mapNotNull { it.workId.intValue() })
            val items = ordered.mapIndexedNotNull { index, child ->
                try {
                    buildCycleItem(child, index, mini.cards)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (throwable: Throwable) {
                    null
                }
            }
            val complete = items.isNotEmpty() && mini.success && items.all { it.status == SeriesCatalogueStatus.AVAILABLE }
            FantLabCycleResult(
                cycleId = cycleId,
                title = FantLabMapper.clean(cycle.workName),
                originalTitle = FantLabMapper.clean(cycle.originalName),
                authors = cycle.authors.mapNotNull { FantLabMapper.clean(it.name) }.joinToString(", "),
                items = items,
                complete = complete,
                technicalMessage = if (mini.success) null else "mini-cards unavailable",
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            FantLabCycleResult(
                cycleId = cycleId,
                title = null,
                originalTitle = null,
                authors = "",
                items = emptyList(),
                complete = false,
                technicalMessage = throwable::class.java.simpleName,
            )
        }
    }

    private fun buildCycleItem(
        child: FantLabChild,
        index: Int,
        cards: Map<Int, FantLabMiniWork>,
    ): FantLabCycleItem? {
        val id = child.workId.intValue() ?: return null
        val card = cards[id]
        return FantLabCycleItem(
            externalId = "work:$id",
            title = FantLabMapper.clean(card?.name)
                ?: FantLabMapper.clean(child.workName)
                ?: FantLabMapper.clean(child.originalName)
                ?: "Без названия",
            originalTitle = FantLabMapper.clean(card?.originalName)
                ?: FantLabMapper.clean(child.originalName),
            altTitles = (child.alternativeName ?: "")
                .split(';').mapNotNull(FantLabMapper::clean).distinct(),
            authors = card?.creators?.authors?.mapNotNull { FantLabMapper.clean(it.name) }
                ?.filter { it.isNotBlank() }?.joinToString(", ")
                ?.takeIf { it.isNotBlank() }
                ?: child.authors.mapNotNull { FantLabMapper.clean(it.name) }.joinToString(", "),
            position = index + 1,
            year = card?.year.intValue()?.takeIf { it > 0 }
                ?: child.workYear.intValue()?.takeIf { it > 0 },
            description = FantLabMapper.clean(card?.description)
                ?: FantLabMapper.clean(child.description),
            coverUrl = FantLabMapper.imageUrl(card?.imagePreview ?: card?.image),
            status = if (card == null) SeriesCatalogueStatus.INCOMPLETE else SeriesCatalogueStatus.AVAILABLE,
        )
    }

    private fun isCompositionItem(child: FantLabChild): Boolean {
        val type = (child.workTypeName ?: child.workType).orEmpty().lowercase()
        if (type in setOf("cycle", "цикл", "epic", "роман-эпопея", "encyclopedy", "энциклопедия/справочник")) {
            return false
        }
        return FantLabMapper.isLiteraryChild(child)
    }

    private data class MiniCardsResult(
        val cards: Map<Int, FantLabMiniWork>,
        val success: Boolean,
    )

    private suspend fun loadMiniCards(ids: List<Int>): MiniCardsResult {
        if (ids.isEmpty()) return MiniCardsResult(emptyMap(), true)
        val cards = mutableMapOf<Int, FantLabMiniWork>()
        var success = true
        ids.distinct().chunked(200).forEach { chunk ->
            try {
                val response = http.get(
                    url = buildUrl("search-ids", listOf("w" to chunk.joinToString(","))),
                    userAgent = USER_AGENT,
                )
                if (!response.isSuccessful) {
                    success = false
                } else {
                    val parsed = json.decodeFromString(
                        FantLabMiniCardsResponse.serializer(),
                        response.body.orEmpty(),
                    )
                    parsed.works.forEach { work ->
                        work.id.intValue()?.let { id -> cards[id] = work }
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                success = false
            }
        }
        return MiniCardsResult(cards, success)
    }

    private companion object {
        const val DEFAULT_BASE_URL = "https://api.fantlab.ru/"
        const val USER_AGENT = "LIBRARIUM/0.3 (Android book catalogue; FantLab API)"
        const val PAGE_SIZE = 25
        const val MAX_WORKS = 4
        const val MAX_CYCLE_CHILDREN = 8
        const val MAX_CHILD_EXTENDED = 2
        const val MAX_CYCLE_DEPTH = 3
    }
}

