package com.librarium.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Official FantLab API v0.9 models. IDs/years are JsonElement because the API may return strings. */
@Serializable
data class FantLabSearchResponse(
    val matches: List<FantLabSearchMatch> = emptyList(),
    val total: JsonElement? = null,
    @SerialName("total_found") val totalFound: JsonElement? = null,
    val error: String? = null,
    val warning: String? = null,
)

@Serializable
data class FantLabSearchMatch(
    @SerialName("work_id") val workId: JsonElement? = null,
    val name: String? = null,
    val rusname: String? = null,
    val altname: String? = null,
    val fullname: String? = null,
    @SerialName("all_autor_name") val allAuthorsOriginal: String? = null,
    @SerialName("all_autor_rusname") val allAuthorsRussian: String? = null,
    val year: JsonElement? = null,
    @SerialName("name_show_im") val typeLabel: String? = null,
    @SerialName("work_type_id") val workTypeId: JsonElement? = null,
    @SerialName("pic_edition_id") val pictureEditionId: JsonElement? = null,
)

@Serializable
data class FantLabWork(
    @SerialName("work_id") val workId: JsonElement? = null,
    @SerialName("work_name") val workName: String? = null,
    @SerialName("work_name_orig") val originalName: String? = null,
    @SerialName("work_name_alts") val alternativeNames: List<String> = emptyList(),
    val authors: List<FantLabAuthor> = emptyList(),
    @SerialName("work_year") val workYear: JsonElement? = null,
    @SerialName("work_description") val description: String? = null,
    @SerialName("work_type") val workType: String? = null,
    @SerialName("work_type_name") val workTypeName: String? = null,
    @SerialName("work_type_id") val workTypeId: JsonElement? = null,
    val image: String? = null,
    @SerialName("image_preview") val imagePreview: String? = null,
    @SerialName("lang_code") val languageCode: String? = null,
    @SerialName("editions_blocks") val editionBlocks: Map<String, FantLabEditionBlock?> = emptyMap(),
    val children: List<FantLabChild> = emptyList(),
    val parents: JsonElement? = null,
)

@Serializable
data class FantLabAuthor(
    val id: JsonElement? = null,
    val name: String? = null,
    @SerialName("name_orig") val originalName: String? = null,
    val type: String? = null,
)

@Serializable
data class FantLabEditionBlock(
    val block: String? = null,
    val id: JsonElement? = null,
    val name: String? = null,
    val title: String? = null,
    val list: List<FantLabEdition> = emptyList(),
)

@Serializable
data class FantLabEdition(
    @SerialName("edition_id") val editionId: JsonElement? = null,
    val name: String? = null,
    val year: JsonElement? = null,
    val isbn: String? = null,
    val publisher: String? = null,
    val pages: JsonElement? = null,
    @SerialName("lang_code") val languageCode: String? = null,
    val series: String? = null,
    @SerialName("pic_num") val pictureCount: JsonElement? = null,
)

@Serializable
data class FantLabChild(
    @SerialName("work_id") val workId: JsonElement? = null,
    @SerialName("work_name") val workName: String? = null,
    @SerialName("work_name_orig") val originalName: String? = null,
    @SerialName("work_name_alt") val alternativeName: String? = null,
    @SerialName("work_year") val workYear: JsonElement? = null,
    @SerialName("work_description") val description: String? = null,
    @SerialName("work_type") val workType: String? = null,
    @SerialName("work_type_name") val workTypeName: String? = null,
    @SerialName("work_type_id") val workTypeId: JsonElement? = null,
    val authors: List<FantLabAuthor> = emptyList(),
    val deep: JsonElement? = null,
    @SerialName("has_children") val hasChildren: JsonElement? = null,
    @SerialName("parent_work_id") val parentWorkId: JsonElement? = null,
    @SerialName("work_root_saga") val rootSaga: List<FantLabRootSaga> = emptyList(),
)

@Serializable
data class FantLabRootSaga(
    @SerialName("work_id") val workId: JsonElement? = null,
    @SerialName("work_name") val workName: String? = null,
)

@Serializable
data class FantLabParentCycle(
    val workId: Int? = null,
    val workName: String? = null,
    val workType: String? = null,
    val workYear: Int? = null,
)

internal fun JsonElement?.intValue(): Int? {
    if (this == null || this is JsonNull) return null
    val primitive = this as? JsonPrimitive ?: return null
    primitive.contentOrNull?.trim()?.toIntOrNull()?.let { return it }
    return primitive.contentOrNull?.toDoubleOrNull()?.toInt()
}

internal fun JsonElement?.stringValue(): String? {
    if (this == null || this is JsonNull) return null
    return (this as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
}

internal fun JsonElement?.jsonInt(): Int? =
    (this as? JsonPrimitive)?.contentOrNull?.trim()?.toIntOrNull()

internal fun String?.jsonStringOrNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
