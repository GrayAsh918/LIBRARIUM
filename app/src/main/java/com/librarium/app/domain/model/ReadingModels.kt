package com.librarium.app.domain.model

data class ReadingRecord(
    val id: String,
    val workId: String,
    val editionId: String?,
    val format: ReadingFormat,
    val status: ReadingStatus,
    val startedAtEpochMs: Long?,
    val completedAtEpochMs: Long?,
    val startedLocalDate: String?,
    val startedZoneId: String?,
    val completedLocalDate: String?,
    val completedZoneId: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

data class ReadingSession(
    val id: String,
    val readingRecordId: String,
    val entryMode: SessionEntryMode,
    val state: SessionState,
    val startedAtEpochMs: Long?,
    val endedAtEpochMs: Long?,
    val sessionDate: String,
    val zoneId: String,
    val durationSeconds: Long,
    val startedElapsedRealtimeMs: Long?,
    val bootCountAtStart: Long?,
    val createdAt: Long,
    val updatedAt: Long,
)

data class ReadingRecordWithSessions(
    val record: ReadingRecord,
    val sessions: List<ReadingSession>,
) {
    /** Only completed sessions count towards active reading time. */
    val activeSeconds: Long
        get() = sessions.filter { it.state == SessionState.COMPLETED }.sumOf { it.durationSeconds }
}

data class WorkSummary(
    val work: Work,
    val cover: Cover? = null,
    val authorNames: String,
    val seriesNames: List<String>,
    val collectionNames: List<String>,
    val latestStatus: ReadingStatus?,
    val latestFormat: ReadingFormat?,
    val activeRecord: ReadingRecord?,
    val activeTimeSeconds: Long,
    val lastActivityAt: Long,
    val completedRecordCount: Int,
    val hasOpenTimer: Boolean,
)

data class WorkDetails(
    val work: Work,
    val authors: List<Author>,
    val editions: List<Edition>,
    val cover: Cover?,
    val seriesMemberships: List<SeriesMembership>,
    val collectionMemberships: List<CollectionMembership>,
    val records: List<ReadingRecordWithSessions>,
) {
    val activeTimeSeconds: Long
        get() = records.sumOf { it.activeSeconds }

    val latestRecord: ReadingRecord?
        get() = records.maxByOrNull { it.record.updatedAt }?.record

    val activeRecord: ReadingRecord?
        get() = records.map { it.record }.firstOrNull { it.status.isOpen }
}

data class GroupMember(
    val work: Work,
    val authorNames: String,
    val positionLabel: String?,
    val completed: Boolean,
    val activeSeconds: Long,
    val activeRecordId: String?,
    val activeRecordStatus: ReadingStatus?,
)

data class SeriesCatalogueItem(
    val id: String,
    val seriesId: String,
    val title: String,
    val originalTitle: String?,
    val altTitles: List<String>,
    val authors: String,
    val position: Double?,
    val positionLabel: String?,
    val year: Int?,
    val description: String?,
    val cover: Cover?,
    val workId: String?,
    val status: SeriesCatalogueStatus,
    val readingStatus: ReadingStatus?,
    val readingFormat: ReadingFormat? = null,
    val completed: Boolean,
    val activeRecordId: String?,
    val activeSeconds: Long,
) {
    val inLibrary: Boolean get() = workId != null
}

data class SeriesDetails(
    val series: Series,
    val cover: Cover?,
    val members: List<GroupMember>,
    val catalogueItems: List<SeriesCatalogueItem> = emptyList(),
) {
    val completedWorks: Int
        get() = if (catalogueItems.isNotEmpty()) {
            catalogueItems.filter { it.completed }.mapNotNull { it.workId }.distinct().size
        } else {
            members.count { it.completed }
        }

    val totalWorks: Int
        get() = if (catalogueItems.isNotEmpty()) catalogueItems.size else members.size

    val inLibraryWorks: Int
        get() = if (catalogueItems.isNotEmpty()) {
            catalogueItems.mapNotNull { it.workId }.distinct().size
        } else {
            members.size
        }

    val activeTimeSeconds: Long
        get() = members.sumOf { it.activeSeconds }
}

data class CollectionDetails(
    val collection: Collection,
    val cover: Cover?,
    val members: List<GroupMember>,
) {
    val completedWorks: Int
        get() = members.count { it.completed }

    val activeTimeSeconds: Long
        get() = members.sumOf { it.activeSeconds }
}

data class OpenTimer(
    val session: ReadingSession,
    val record: ReadingRecord,
    val work: Work,
    val authorNames: String,
    val cover: Cover?,
)

data class WorkDraft(
    val id: String? = null,
    val title: String,
    val subtitle: String? = null,
    val authors: List<String> = emptyList(),
    val description: String? = null,
    val publicationYear: Int? = null,
    val languageCode: String? = null,
    val workType: WorkType = WorkType.NOVEL,
    val pageCount: Int? = null,
    val coverId: String? = null,
    val coverDraft: CoverDraft? = null,
)

data class CollectionDraft(
    val id: String? = null,
    val title: String,
    val description: String? = null,
    val editorOrAuthor: String? = null,
    val publisher: String? = null,
    val publicationYear: Int? = null,
    val isbn: String? = null,
    val coverId: String? = null,
    val coverDraft: CoverDraft? = null,
)

data class SeriesDraft(
    val id: String? = null,
    val name: String,
    val description: String? = null,
    val coverId: String? = null,
    val coverDraft: CoverDraft? = null,
)
