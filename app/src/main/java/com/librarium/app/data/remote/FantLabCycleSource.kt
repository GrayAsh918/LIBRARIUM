package com.librarium.app.data.remote

import com.librarium.app.domain.model.SeriesCatalogueStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** One item of a cycle as returned by FantLab, independent of the personal library. */
data class FantLabCycleItem(
    val externalId: String,
    val title: String,
    val originalTitle: String?,
    val altTitles: List<String>,
    val authors: String,
    val position: Int,
    val year: Int?,
    val description: String?,
    val coverUrl: String?,
    val status: SeriesCatalogueStatus,
)

data class FantLabCycleResult(
    val cycleId: Int,
    val title: String?,
    val originalTitle: String?,
    val authors: String,
    val items: List<FantLabCycleItem>,
    val complete: Boolean,
    val technicalMessage: String? = null,
)

/** Source abstraction so cycle synchronization can be tested without real HTTP. */
interface SeriesCatalogueSource {
    suspend fun fetchCycle(cycleId: Int): FantLabCycleResult?
}

@Serializable
data class FantLabMiniCardsResponse(
    val works: List<FantLabMiniWork> = emptyList(),
)

@Serializable
data class FantLabMiniWork(
    val id: JsonElement? = null,
    val name: String? = null,
    @SerialName("name_orig") val originalName: String? = null,
    val description: String? = null,
    val image: String? = null,
    @SerialName("image_preview") val imagePreview: String? = null,
    val year: JsonElement? = null,
    @SerialName("name_type") val typeName: String? = null,
    val creators: FantLabMiniCreators? = null,
)

@Serializable
data class FantLabMiniCreators(
    val authors: List<FantLabMiniAuthor> = emptyList(),
)

@Serializable
data class FantLabMiniAuthor(
    val name: String? = null,
)
