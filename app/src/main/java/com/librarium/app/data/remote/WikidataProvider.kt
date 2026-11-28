package com.librarium.app.data.remote

import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * Supplementary Russian/English metadata source. Wikipedia's official Search API is used only
 * to find Wikidata items; metadata comes from Wikidata claims (CC0). No HTML is parsed.
 */
class WikidataProvider(
    client: OkHttpClient,
    private val json: Json,
    wikipediaBaseUrl: String? = null,
    wikidataBaseUrl: String = DEFAULT_WIKIDATA_URL,
) : BookSearchProvider {

    override val provider: ExternalProvider = ExternalProvider.WIKIDATA
    override val timeoutMillis: Long = 15_000

    private val wikipediaBaseOverride = wikipediaBaseUrl
    private val wikidataBaseUrl = wikidataBaseUrl.trimEnd('/') + "/"
    private val http = HttpTextClient(client)

    override suspend fun search(query: String, page: Int): ProviderSearchOutcome {
        val normalized = query.trim()
        if (normalized.isEmpty() || page > 0) {
            return ProviderSearchOutcome(provider, SearchProviderStatus.EMPTY)
        }
        val language = if (normalized.any { it in 'А'..'я' || it == 'Ё' || it == 'ё' }) "ru" else "en"
        return withContext(Dispatchers.IO) {
            try {
                var last: ProviderSearchOutcome? = null
                for (attempt in searchAttempts(normalized, language)) {
                    val outcome = searchOnce(attempt, language)
                    if (outcome.books.isNotEmpty()) return@withContext outcome
                    last = outcome
                    if (outcome.status == SearchProviderStatus.RATE_LIMITED ||
                        outcome.status == SearchProviderStatus.UNAVAILABLE ||
                        outcome.status == SearchProviderStatus.TIMEOUT
                    ) {
                        return@withContext outcome
                    }
                }
                last ?: ProviderSearchOutcome(provider, SearchProviderStatus.EMPTY)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                unexpectedFailure(provider, throwable)
            }
        }
    }

    private suspend fun searchOnce(query: String, language: String): ProviderSearchOutcome {
        val wikiBase = wikipediaBaseOverride ?: "https://$language.wikipedia.org/"
        val wiki = http.get(
            url = buildUrl(
                base = wikiBase,
                path = "w/api.php",
                params = listOf(
                    "action" to "query",
                    "generator" to "search",
                    "gsrsearch" to query,
                    "gsrlimit" to MAX_PAGES.toString(),
                    "prop" to "pageprops",
                    "ppprop" to "wikibase_item",
                    "format" to "json",
                    "formatversion" to "2",
                ),
            ),
            userAgent = USER_AGENT,
        )
        if (!wiki.isSuccessful) return httpFailure(provider, wiki.code, "wikipedia http ${wiki.code}")
        val pages = try {
            json.decodeFromString(WikipediaSearchResponse.serializer(), wiki.body.orEmpty()).query?.pages.orEmpty()
        } catch (exception: Exception) {
            return httpFailure(provider, wiki.code, "wikipedia parse: ${exception::class.java.simpleName}")
        }
        val qids = pages.mapNotNull { it.pageprops?.wikibaseItem }.distinct().take(MAX_ENTITIES)
        if (qids.isEmpty()) return ProviderSearchOutcome(provider, SearchProviderStatus.EMPTY)
        val titleByQid = pages.mapNotNull { page ->
            page.pageprops?.wikibaseItem?.let { it to page.title }
        }.toMap()

        val response = http.get(
            url = buildUrl(
                base = wikidataBaseUrl,
                path = "w/api.php",
                params = listOf(
                    "action" to "wbgetentities",
                    "ids" to qids.joinToString("|"),
                    "props" to "labels|descriptions|claims",
                    "languages" to "ru|en",
                    "format" to "json",
                    "formatversion" to "2",
                ),
            ),
            userAgent = USER_AGENT,
        )
        if (!response.isSuccessful) {
            return httpFailure(provider, response.code, "wikidata http ${response.code}")
        }
        val entities = try {
            json.decodeFromString(WikidataEntitiesResponse.serializer(), response.body.orEmpty()).entities
        } catch (exception: Exception) {
            return httpFailure(provider, response.code, "wikidata parse: ${exception::class.java.simpleName}")
        }
        val valid = qids.mapNotNull { qid -> entities[qid]?.let { qid to it } }
            .filter { (_, entity) -> WikidataMapper.isLiteraryWork(entity) }
        if (valid.isEmpty()) return ProviderSearchOutcome(provider, SearchProviderStatus.EMPTY)

        val referenceIds = valid.flatMap { (_, entity) -> WikidataMapper.referenceIds(entity) }
            .distinct()
            .take(MAX_REFERENCES)
        val labels = if (referenceIds.isEmpty()) emptyMap() else fetchLabels(referenceIds)
        val books = valid.mapNotNull { (qid, entity) ->
            WikidataMapper.toBook(qid, entity, language, titleByQid[qid], labels)
        }.sortedByDescending { book -> relevance(book.title, query) }
        return ProviderSearchOutcome(
            provider = provider,
            status = if (books.isEmpty()) SearchProviderStatus.EMPTY else SearchProviderStatus.SUCCESS,
            books = books,
            hasMore = false,
        )
    }


    private suspend fun fetchLabels(ids: List<String>): Map<String, String> {
        val response = http.get(
            url = buildUrl(
                base = wikidataBaseUrl,
                path = "w/api.php",
                params = listOf(
                    "action" to "wbgetentities",
                    "ids" to ids.joinToString("|"),
                    "props" to "labels",
                    "languages" to "ru|en",
                    "format" to "json",
                    "formatversion" to "2",
                ),
            ),
            userAgent = USER_AGENT,
        )
        if (!response.isSuccessful) return emptyMap()
        return try {
            val entities = json.decodeFromString(WikidataEntitiesResponse.serializer(), response.body.orEmpty()).entities
            entities.mapNotNull { (id, entity) ->
                val label = entity.labels["ru"]?.value?.takeIf { it.isNotBlank() }
                    ?: entity.labels["en"]?.value?.takeIf { it.isNotBlank() }
                label?.let { id to it }
            }.toMap()
        } catch (exception: Exception) {
            emptyMap()
        }
    }

    private fun relevance(title: String, query: String): Int {
        val normalizedTitle = normalizeForMatch(title)
        return normalizeForMatch(query)
            .split(' ')
            .filter { it.length > 1 }
            .count { token -> normalizedTitle.contains(token) }
    }

    private fun searchAttempts(query: String, language: String): List<String> {
        val tokens = query.split(Regex("\\s+")).filter { it.isNotBlank() }
        val attempts = buildList {
            add(query)
            if (tokens.size >= 3) add(tokens.dropLast(1).joinToString(" "))
            if (language == "en" && tokens.size >= 4) add(tokens.dropLast(2).joinToString(" "))
        }.distinct()
        return attempts.take(MAX_ATTEMPTS)
    }

    private fun buildUrl(base: String, path: String, params: List<Pair<String, String>>): HttpUrl {
        val builder = (base.trimEnd('/') + "/").toHttpUrl().newBuilder()
        path.split('/').filter { it.isNotBlank() }.forEach { builder.addPathSegment(it) }
        params.forEach { (name, value) -> builder.addQueryParameter(name, value) }
        return builder.build()
    }

    private companion object {
        const val DEFAULT_WIKIDATA_URL = "https://www.wikidata.org/"
        const val USER_AGENT = "LIBRARIUM/0.2 (Android book catalogue search)"
        const val MAX_PAGES = 6
        const val MAX_ENTITIES = 6
        const val MAX_REFERENCES = 40
        const val MAX_ATTEMPTS = 3
    }
}
