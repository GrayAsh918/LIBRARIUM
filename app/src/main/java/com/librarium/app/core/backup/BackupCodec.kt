package com.librarium.app.core.backup

import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CollectionEntity
import com.librarium.app.data.local.entity.CollectionItemEntity
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.EditionEntity
import com.librarium.app.data.local.entity.ExternalReferenceEntity
import com.librarium.app.data.local.entity.ReadingRecordEntity
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.local.entity.WorkAuthorEntity
import com.librarium.app.data.local.entity.WorkEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Versioned backup payload. The format version is independent from the Room schema version. */
@Serializable
data class BackupData(
    val formatVersion: Int = BackupCodec.FORMAT_VERSION,
    val covers: List<CoverEntity> = emptyList(),
    val works: List<WorkEntity> = emptyList(),
    val authors: List<AuthorEntity> = emptyList(),
    val workAuthors: List<WorkAuthorEntity> = emptyList(),
    val editions: List<EditionEntity> = emptyList(),
    val series: List<SeriesEntity> = emptyList(),
    val seriesWorks: List<SeriesWorkEntity> = emptyList(),
    val seriesCatalogueItems: List<SeriesCatalogueItemEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val collectionItems: List<CollectionItemEntity> = emptyList(),
    val readingRecords: List<ReadingRecordEntity> = emptyList(),
    val readingSessions: List<ReadingSessionEntity> = emptyList(),
    val externalReferences: List<ExternalReferenceEntity> = emptyList(),
)

@Serializable
data class BackupManifest(
    val formatVersion: Int,
    val createdAtEpochMs: Long,
    val appVersion: String? = null,
    val dataSha256: String,
    val counts: Map<String, Int> = emptyMap(),
)

class ParsedBackup(
    val manifest: BackupManifest,
    val data: BackupData,
    val coverFiles: Map<String, ByteArray>,
)

object BackupCodec {

    const val FORMAT_VERSION = 2
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val DATA_ENTRY = "data.json"
    const val COVERS_PREFIX = "covers/"

    private const val MAX_MANIFEST_BYTES = 1 * 1024 * 1024
    private const val MAX_DATA_BYTES = 96 * 1024 * 1024
    private const val MAX_COVER_BYTES = 24 * 1024 * 1024
    private const val MAX_TOTAL_COVER_BYTES = 512 * 1024 * 1024

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun encode(data: BackupData): ByteArray = json.encodeToString(BackupData.serializer(), data).encodeToByteArray()

    fun decode(bytes: ByteArray): BackupData =
        runCatching { json.decodeFromString(BackupData.serializer(), bytes.decodeToString()) }
            .getOrElse { throw com.librarium.app.domain.model.DomainException(
                com.librarium.app.domain.model.DomainError.BACKUP_INVALID,
                "Cannot parse backup data",
                it,
            ) }

    fun sha256(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun manifest(dataBytes: ByteArray, createdAtEpochMs: Long, appVersion: String?, data: BackupData): BackupManifest =
        BackupManifest(
            formatVersion = FORMAT_VERSION,
            createdAtEpochMs = createdAtEpochMs,
            appVersion = appVersion,
            dataSha256 = sha256(dataBytes),
            counts = mapOf(
                "works" to data.works.size,
                "authors" to data.authors.size,
                "editions" to data.editions.size,
                "series" to data.series.size,
                "seriesCatalogueItems" to data.seriesCatalogueItems.size,
                "collections" to data.collections.size,
                "readingRecords" to data.readingRecords.size,
                "readingSessions" to data.readingSessions.size,
                "covers" to data.covers.size,
            ),
        )

    fun encodeManifest(manifest: BackupManifest): ByteArray =
        json.encodeToString(BackupManifest.serializer(), manifest).encodeToByteArray()

    fun readCoverEntry(bytes: ByteArray, entryName: String): ByteArray =
        if (bytes.size > MAX_COVER_BYTES) {
            throw invalid("Cover entry is too large: $entryName")
        } else {
            bytes
        }

    fun invalid(message: String) = com.librarium.app.domain.model.DomainException(
        com.librarium.app.domain.model.DomainError.BACKUP_INVALID,
        message,
    )

    fun maxDataBytes() = MAX_DATA_BYTES
    fun maxManifestBytes() = MAX_MANIFEST_BYTES
    fun maxTotalCoverBytes() = MAX_TOTAL_COVER_BYTES
    const val DATA_FILE = DATA_ENTRY
    const val MANIFEST_FILE = MANIFEST_ENTRY
}
