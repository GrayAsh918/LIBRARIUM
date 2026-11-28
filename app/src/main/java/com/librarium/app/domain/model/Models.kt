package com.librarium.app.domain.model

import java.time.LocalDate

data class Author(
    val id: String,
    val displayName: String,
)

data class Cover(
    val id: String,
    val relativePath: String,
    val thumbnailRelativePath: String?,
    val mimeType: String?,
    val width: Int?,
    val height: Int?,
    val sha256: String?,
    val sourceProvider: String?,
    val sourceUrl: String?,
    val createdAt: Long,
)

/** A freshly imported cover file that is not yet persisted in the database. */
data class CoverDraft(
    val relativePath: String,
    val thumbnailRelativePath: String?,
    val mimeType: String?,
    val width: Int?,
    val height: Int?,
    val sha256: String?,
    val sourceProvider: String? = null,
    val sourceUrl: String? = null,
)

data class Work(
    val id: String,
    val title: String,
    val subtitle: String?,
    val description: String?,
    val publicationYear: Int?,
    val languageCode: String?,
    val workType: WorkType,
    val pageCount: Int?,
    val sortTitle: String,
    val coverId: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

data class Edition(
    val id: String,
    val workId: String,
    val title: String?,
    val publisher: String?,
    val publicationYear: Int?,
    val isbn10: String?,
    val isbn13: String?,
    val languageCode: String?,
    val pageCount: Int?,
    val formatHint: EditionFormat?,
    val createdAt: Long,
    val updatedAt: Long,
)

data class Series(
    val id: String,
    val name: String,
    val description: String?,
    val coverId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val provider: ExternalProvider? = null,
    val externalId: String? = null,
    val syncStatus: SeriesSyncStatus = SeriesSyncStatus.NOT_LOADED,
    val lastSyncedAt: Long? = null,
    val lastSyncAttemptAt: Long? = null,
)

data class SeriesMembership(
    val series: Series,
    val position: Double?,
    val positionLabel: String?,
)

data class Collection(
    val id: String,
    val title: String,
    val description: String?,
    val editorOrAuthor: String?,
    val publisher: String?,
    val publicationYear: Int?,
    val isbn: String?,
    val coverId: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

data class CollectionMembership(
    val collection: Collection,
    val position: Int,
)

data class LibraryFilterState(
    val query: String = "",
    val status: ReadingStatus? = null,
    val sort: LibrarySort = LibrarySort.DATE_ADDED,
)

enum class LibrarySort { TITLE, AUTHOR, DATE_ADDED, START_DATE, COMPLETION_DATE, LAST_ACTIVITY }

data class DateRange(
    val start: LocalDate?,
    val endExclusive: LocalDate?,
)
