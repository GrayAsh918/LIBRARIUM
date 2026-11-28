package com.librarium.app.domain.backup

data class BackupSummary(
    val formatVersion: Int,
    val works: Int,
    val authors: Int,
    val editions: Int,
    val series: Int,
    val collections: Int,
    val readingRecords: Int,
    val readingSessions: Int,
    val covers: Int,
    val seriesCatalogueItems: Int = 0,
)

data class BackupPreview(
    val formatVersion: Int,
    val createdAtEpochMs: Long,
    val appVersion: String?,
    val works: Int,
    val editions: Int,
    val series: Int,
    val collections: Int,
    val readingRecords: Int,
    val readingSessions: Int,
    val covers: Int,
    val seriesCatalogueItems: Int = 0,
)

enum class ImportMode { MERGE, REPLACE }

data class ImportSummary(
    val mode: ImportMode,
    val worksImported: Int,
    val worksSkipped: Int,
    val coversImported: Int,
    val sessionsSkipped: Int = 0,
)
