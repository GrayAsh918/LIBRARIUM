package com.librarium.app.data.remote

import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueEdition
import com.librarium.app.domain.model.CatalogueSource
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.WorkType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Pure mapping/cleanup for FantLab responses. No network access. */
internal object FantLabMapper {

    private val allowedSearchTypes = setOf(
        "роман", "повесть", "рассказ", "новелла", "поэма", "пьеса", "эссе",
        "роман-эпопея", "цикл", "сборник", "антология", "микрорассказ", "очерк",
    )

    private val forbiddenSearchTypes = setOf(
        "рецензия", "статья", "отзыв", "киносценарий", "отрывок", "монография",
        "энциклопедия/справочник", "словарь", "комикс", "плакат",
    )

    private val russianBookTypes = setOf(
        "роман", "повесть", "рассказ", "новелла", "поэма", "пьеса", "эссе",
        "роман-эпопея", "сборник", "антология", "микрорассказ", "очерк",
    )

    private val literaryEnglishTypes = setOf(
        "novel", "shortstory", "story", "novella", "poem", "play", "essay", "epic",
        "collection", "anthology", "microstory",
    )

    fun isSearchCandidate(match: FantLabSearchMatch): Boolean {
        val label = match.typeLabel?.trim()?.lowercase() ?: return false
        if (label in forbiddenSearchTypes) return false
        return label in allowedSearchTypes
    }

    fun isCycle(entity: FantLabWork): Boolean {
        val name = (entity.workTypeName ?: entity.workType).orEmpty().lowercase()
        return name == "cycle" || name == "цикл"
    }

    fun isLiteraryChild(child: FantLabChild): Boolean {
        val name = (child.workTypeName ?: child.workType).orEmpty().lowercase()
        if (name == "cycle" || name == "цикл") return false
        if (name.isNotEmpty()) return name in literaryEnglishTypes || name in russianBookTypes
        return true
    }

    fun mapWorkType(entity: FantLabWork): WorkType? =
        mapWorkType(entity.workTypeName ?: entity.workType)

    fun mapWorkType(raw: String?): WorkType? {
        val name = raw.orEmpty().trim().lowercase()
        if (name.isEmpty()) return null
        return when {
            name.contains("роман-эпопея") || name == "epic" -> WorkType.NOVEL
            name.contains("роман") || name == "novel" -> WorkType.NOVEL
            name.contains("повесть") || name == "novella" || name == "story" -> WorkType.NOVELLA
            name.contains("микрорассказ") || name == "microstory" -> WorkType.SHORT_STORY
            name.contains("рассказ") || name == "shortstory" -> WorkType.SHORT_STORY
            name.contains("новелл") || name == "novelette" -> WorkType.NOVELETTE
            name.contains("сборник") || name.contains("антолог") ||
                name == "collection" || name == "anthology" -> WorkType.STORY_COLLECTION
            name.contains("поэма") || name == "poem" -> WorkType.POEM
            name.contains("пьеса") || name == "play" -> WorkType.PLAY
            name.contains("эссе") || name == "essay" -> WorkType.ESSAY
            name.contains("цикл") || name == "cycle" -> null
            else -> null
        }
    }

    fun editions(entity: FantLabWork): List<CatalogueEdition> {
        val all = entity.editionBlocks.values.filterNotNull().flatMap { it.list }
        val mapped = all.mapNotNull { edition ->
            val id = edition.editionId.intValue() ?: return@mapNotNull null
            CatalogueEdition(
                provider = ExternalProvider.FANTLAB,
                externalId = "edition:$id",
                title = clean(edition.name),
                publisher = clean(edition.publisher),
                year = edition.year.intValue()?.takeIf { it > 0 },
                isbn10 = isbn(edition.isbn).first,
                isbn13 = isbn(edition.isbn).second,
                pageCount = edition.pages.intValue()?.takeIf { it > 0 },
                languageCode = edition.languageCode?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
                coverUrl = null,
                sourceUrl = "https://fantlab.ru/edition$id",
            )
        }
        val russianWithIsbn = mapped.filter {
            it.languageCode == "ru" && (it.isbn13 != null || it.isbn10 != null)
        }
        val russian = mapped.filter { it.languageCode == "ru" && it !in russianWithIsbn }
        val foreignWithIsbn = mapped.filter {
            it.languageCode != "ru" && (it.isbn13 != null || it.isbn10 != null)
        }
        val other = mapped.filter {
            it.languageCode != "ru" && it.isbn13 == null && it.isbn10 == null
        }
        return (russianWithIsbn + russian + foreignWithIsbn + other).take(MAX_EDITIONS)
    }

    fun preferredEdition(editions: List<CatalogueEdition>): CatalogueEdition? =
        editions.firstOrNull { it.languageCode == "ru" && (it.isbn13 != null || it.isbn10 != null) }
            ?: editions.firstOrNull { it.isbn13 != null || it.isbn10 != null }
            ?: editions.firstOrNull()

    fun book(
        match: FantLabSearchMatch,
        entity: FantLabWork,
        editions: List<CatalogueEdition>,
        parentCycles: List<FantLabParentCycle> = emptyList(),
        seriesPosition: Int? = null,
    ): CatalogueBook? {
        val workId = entity.workId.intValue() ?: match.workId.intValue() ?: return null
        val title = clean(entity.workName)
            ?: clean(match.rusname)
            ?: clean(match.name)
            ?: return null
        val original = clean(entity.originalName)
            ?: clean(match.name)?.takeIf { !it.equals(title, ignoreCase = true) }
        val alternative = (entity.alternativeNames.mapNotNull(::clean) +
            (match.altname ?: "").split(';').mapNotNull(::clean))
            .filter { it.isNotBlank() && !it.equals(title, ignoreCase = true) }
            .distinct()
        val authors = entity.authors.mapNotNull { author ->
            clean(author.name) ?: clean(author.originalName)
        }.filter { it.isNotBlank() }.distinct()
            .ifEmpty {
                (match.allAuthorsRussian ?: match.allAuthorsOriginal)
                    ?.split(',')?.mapNotNull(::clean)?.filter { it.isNotBlank() }.orEmpty()
            }
        val preferred = preferredEdition(editions)
        val workYear = entity.workYear.intValue()?.takeIf { it > 0 }
            ?: match.year.intValue()?.takeIf { it > 0 }
        val links = parentCycles.mapNotNull { cycle ->
            val id = cycle.workId ?: return@mapNotNull null
            com.librarium.app.domain.model.CatalogueSeriesLink(
                provider = ExternalProvider.FANTLAB,
                externalId = "series:$id",
                title = clean(cycle.workName),
            )
        }
        return CatalogueBook(
            provider = ExternalProvider.FANTLAB,
            externalId = "work:$workId",
            title = title,
            subtitle = null,
            authors = authors,
            description = clean(entity.description),
            publishedYear = workYear ?: preferred?.year,
            languageCode = preferred?.languageCode ?: entity.languageCode,
            pageCount = preferred?.pageCount,
            publisher = preferred?.publisher,
            isbn10 = preferred?.isbn10,
            isbn13 = preferred?.isbn13,
            coverUrl = normalizeUrl(entity.image ?: entity.imagePreview),
            sources = listOf(
                CatalogueSource(
                    provider = ExternalProvider.FANTLAB,
                    externalId = "work:$workId",
                    url = "https://fantlab.ru/work$workId",
                ),
            ),
            originalTitle = original,
            altTitles = alternative,
            workType = mapWorkType(entity),
            editions = editions,
            seriesTitle = clean(parentCycles.firstOrNull()?.workName),
            seriesExternalId = parentCycles.firstOrNull()?.workId?.let { "series:$it" },
            seriesPosition = seriesPosition,
            seriesLinks = links,
        )
    }


    fun childBook(
        child: FantLabChild,
        cycle: FantLabWork,
        cycleId: Int,
        position: Int,
        editions: List<CatalogueEdition> = emptyList(),
        coverUrl: String? = null,
    ): CatalogueBook? {
        val id = child.workId.intValue() ?: return null
        val title = clean(child.workName) ?: return null
        val authors = child.authors.mapNotNull { clean(it.name) ?: clean(it.originalName) }
            .filter { it.isNotBlank() }.distinct()
        val preferred = preferredEdition(editions)
        return CatalogueBook(
            provider = ExternalProvider.FANTLAB,
            externalId = "work:$id",
            title = title,
            subtitle = null,
            authors = authors,
            description = clean(child.description),
            publishedYear = child.workYear.intValue()?.takeIf { it > 0 } ?: preferred?.year,
            languageCode = preferred?.languageCode,
            pageCount = preferred?.pageCount,
            publisher = preferred?.publisher,
            isbn10 = preferred?.isbn10,
            isbn13 = preferred?.isbn13,
            coverUrl = coverUrl,
            sources = listOf(
                CatalogueSource(
                    provider = ExternalProvider.FANTLAB,
                    externalId = "work:$id",
                    url = "https://fantlab.ru/work$id",
                ),
            ),
            originalTitle = clean(child.originalName),
            altTitles = listOfNotNull(clean(child.alternativeName)),
            workType = mapWorkType(child.workTypeName ?: child.workType),
            editions = editions,
            seriesTitle = clean(cycle.workName),
            seriesExternalId = "series:$cycleId",
            seriesPosition = position,
            seriesLinks = listOf(
                com.librarium.app.domain.model.CatalogueSeriesLink(
                    provider = ExternalProvider.FANTLAB,
                    externalId = "series:$cycleId",
                    title = clean(cycle.workName),
                    position = position,
                ),
            ),
        )
    }

    fun parentCycle(entity: FantLabWork): FantLabParentCycle? = parentCycles(entity).firstOrNull()

    fun parentCycles(entity: FantLabWork): List<FantLabParentCycle> {
        val cycles = (entity.parents as? JsonObject)?.get("cycles") ?: return emptyList()
        val objects = mutableListOf<JsonObject>()
        fun collect(element: kotlinx.serialization.json.JsonElement?) {
            when (element) {
                is JsonArray -> element.forEach(::collect)
                is JsonObject -> {
                    if (element["work_id"] != null) {
                        objects += element
                    } else {
                        collect(element["value"])
                    }
                }
                else -> Unit
            }
        }
        collect(cycles)
        return objects.mapNotNull { first ->
            val id = first["work_id"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
            FantLabParentCycle(
                workId = id,
                workName = first["work_name"]?.jsonPrimitive?.contentOrNull,
                workType = first["work_type"]?.jsonPrimitive?.contentOrNull,
                workYear = first["work_year"]?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
            )
        }.distinctBy { it.workId }
    }

    fun clean(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val withoutTags = value
            .replace(Regex("<[^>]*>"), " ")
            .replace(Regex("\\[/?[A-Za-z]+(?:=[^\\]]*)?\\]"), " ")
            .replace("&quot;", "\"")
            .replace("&laquo;", "«")
            .replace("&raquo;", "»")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return withoutTags.takeIf { it.isNotEmpty() }
    }

    private fun normalizeUrl(value: String?): String? {
        val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            text.startsWith("//") -> "https:$text"
            text.startsWith("http://") -> "https://" + text.removePrefix("http://")
            text.startsWith("https://") -> text
            text.startsWith("/") -> "https://fantlab.ru$text"
            else -> "https://fantlab.ru/$text"
        }
    }

    fun imageUrl(value: String?): String? = normalizeUrl(value)

    private fun isbn(raw: String?): Pair<String?, String?> {
        val candidates = raw.orEmpty()
            .split(',', ';')
            .map { it.replace(Regex("[^0-9Xx]"), "").uppercase() }
            .filter { it.length == 10 || it.length == 13 }
            .distinct()
        return candidates.firstOrNull { it.length == 10 } to candidates.firstOrNull { it.length == 13 }
    }

    private const val MAX_EDITIONS = 12
}

