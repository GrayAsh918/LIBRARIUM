package com.librarium.app.data.remote

import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueSource
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Maps Wikidata entities to catalogue candidates. Only entities that are explicitly typed as
 * written/literary works are accepted; missing values are never invented.
 */
internal object WikidataMapper {

    private val acceptedInstanceOf = setOf(
        "Q7725634", // literary work
        "Q571", // book
        "Q8261", // novel
        "Q1279564", // novella
        "Q49084", // short story
        "Q47461344", // written work
        "Q5185279", // poem
        "Q25379", // play
        "Q35760", // essay
    )

    fun isLiteraryWork(entity: WikidataEntity): Boolean =
        claimIds(entity, "P31").any { it in acceptedInstanceOf }

    fun referenceIds(entity: WikidataEntity): Set<String> =
        (claimIds(entity, "P50") + claimIds(entity, "P123")).toSet()

    fun toBook(
        qid: String,
        entity: WikidataEntity,
        language: String,
        pageTitle: String?,
        referenceLabels: Map<String, String>,
    ): CatalogueBook? {
        val title = entity.labels[language]?.value?.trim()?.takeIf { it.isNotEmpty() }
            ?: entity.labels["ru"]?.value?.trim()?.takeIf { it.isNotEmpty() }
            ?: entity.labels["en"]?.value?.trim()?.takeIf { it.isNotEmpty() }
            ?: pageTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null

        val authors = claimIds(entity, "P50")
            .mapNotNull { referenceLabels[it]?.trim()?.takeIf { name -> name.isNotEmpty() } }
            .distinct()
        val publisher = claimIds(entity, "P123")
            .firstNotNullOfOrNull { referenceLabels[it]?.trim()?.takeIf { name -> name.isNotEmpty() } }
        val isbn13 = claimString(entity, "P212")?.replace("-", "")?.takeIf { it.length == 13 }
        val isbn10 = claimString(entity, "P957")?.replace("-", "")?.takeIf { it.length == 10 }
        val description = entity.descriptions[language]?.value?.trim()?.takeIf { it.isNotEmpty() }
            ?: entity.descriptions["ru"]?.value?.trim()?.takeIf { it.isNotEmpty() }
            ?: entity.descriptions["en"]?.value?.trim()?.takeIf { it.isNotEmpty() }

        return CatalogueBook(
            provider = ExternalProvider.WIKIDATA,
            externalId = qid,
            title = title,
            subtitle = null,
            authors = authors,
            description = description,
            publishedYear = claimYear(entity, "P577"),
            languageCode = null,
            pageCount = claimAmount(entity, "P1104"),
            publisher = publisher,
            isbn10 = isbn10,
            isbn13 = isbn13,
            coverUrl = null,
            sources = listOf(
                CatalogueSource(
                    provider = ExternalProvider.WIKIDATA,
                    externalId = qid,
                    url = "https://www.wikidata.org/wiki/$qid",
                ),
            ),
        )
    }

    private fun claimIds(entity: WikidataEntity, property: String): List<String> =
        entity.claims[property].orEmpty().mapNotNull { claim ->
            claim.mainsnak?.datavalue?.value?.asObject()?.get("id")?.jsonPrimitive?.contentOrNull
        }

    private fun claimString(entity: WikidataEntity, property: String): String? =
        entity.claims[property].orEmpty().firstNotNullOfOrNull { claim ->
            (claim.mainsnak?.datavalue?.value as? JsonPrimitive)?.contentOrNull
        }

    private fun claimYear(entity: WikidataEntity, property: String): Int? =
        entity.claims[property].orEmpty().firstNotNullOfOrNull { claim ->
            claim.mainsnak?.datavalue?.value?.asObject()
                ?.get("time")?.jsonPrimitive?.contentOrNull
                ?.let { Regex("""[+-](\d{4})""").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
        }

    private fun claimAmount(entity: WikidataEntity, property: String): Int? =
        entity.claims[property].orEmpty().firstNotNullOfOrNull { claim ->
            claim.mainsnak?.datavalue?.value?.asObject()
                ?.get("amount")?.jsonPrimitive?.contentOrNull
                ?.replace("+", "")
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
        }

    private fun kotlinx.serialization.json.JsonElement?.asObject(): JsonObject? = this as? JsonObject
}
