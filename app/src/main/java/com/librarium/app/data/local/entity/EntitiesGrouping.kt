package com.librarium.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.SeriesSyncStatus
import com.librarium.app.domain.model.SessionEntryMode
import com.librarium.app.domain.model.SessionState
import kotlinx.serialization.Serializable

@Entity(
    tableName = "series",
    foreignKeys = [
        ForeignKey(
            entity = CoverEntity::class,
            parentColumns = ["id"],
            childColumns = ["coverId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("name"),
        Index("coverId"),
        Index(value = ["provider", "externalId"], unique = true),
    ],
)
@Serializable
data class SeriesEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    val coverId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val provider: ExternalProvider? = null,
    val externalId: String? = null,
    @ColumnInfo(defaultValue = "NOT_LOADED") val syncStatus: SeriesSyncStatus = SeriesSyncStatus.NOT_LOADED,
    val lastSyncedAt: Long? = null,
    val lastSyncAttemptAt: Long? = null,
)

@Entity(
    tableName = "series_works",
    primaryKeys = ["seriesId", "workId"],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WorkEntity::class,
            parentColumns = ["id"],
            childColumns = ["workId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workId"), Index("seriesId", "position")],
)
@Serializable
data class SeriesWorkEntity(
    val seriesId: String,
    val workId: String,
    val position: Double?,
    val positionLabel: String?,
    val addedAt: Long,
)

@Entity(
    tableName = "series_catalogue_items",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WorkEntity::class,
            parentColumns = ["id"],
            childColumns = ["workId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = CoverEntity::class,
            parentColumns = ["id"],
            childColumns = ["coverId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["seriesId", "provider", "externalId"], unique = true),
        Index("workId"),
        Index("coverId"),
        Index(value = ["provider", "externalId"]),
    ],
)
@Serializable
data class SeriesCatalogueItemEntity(
    @PrimaryKey val id: String,
    val seriesId: String,
    val provider: ExternalProvider,
    val externalId: String,
    val title: String,
    val originalTitle: String? = null,
    /** JSON array of alternative titles; kept as text to avoid a second converter. */
    val altTitles: String? = null,
    val authors: String,
    val position: Double? = null,
    val positionLabel: String? = null,
    val year: Int? = null,
    val description: String? = null,
    /** Source preview URL; only used to obtain a local cover, never as the permanent display. */
    val imageUrl: String? = null,
    val coverId: String? = null,
    val workId: String? = null,
    val status: SeriesCatalogueStatus = SeriesCatalogueStatus.AVAILABLE,
    val lastUpdatedAt: Long,
    val lastAttemptAt: Long? = null,
)

@Entity(
    tableName = "collections",
    foreignKeys = [
        ForeignKey(
            entity = CoverEntity::class,
            parentColumns = ["id"],
            childColumns = ["coverId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("title"), Index("coverId")],
)
@Serializable
data class CollectionEntity(
    @PrimaryKey val id: String,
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

@Entity(
    tableName = "collection_items",
    primaryKeys = ["collectionId", "workId"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WorkEntity::class,
            parentColumns = ["id"],
            childColumns = ["workId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workId"), Index("collectionId", "position")],
)
@Serializable
data class CollectionItemEntity(
    val collectionId: String,
    val workId: String,
    val position: Int,
    val addedAt: Long,
)

@Entity(
    tableName = "reading_records",
    foreignKeys = [
        ForeignKey(
            entity = WorkEntity::class,
            parentColumns = ["id"],
            childColumns = ["workId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = EditionEntity::class,
            parentColumns = ["id"],
            childColumns = ["editionId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("workId"),
        Index("editionId"),
        Index("status"),
        Index("startedAtEpochMs"),
        Index("completedAtEpochMs"),
        // Nullable unique key: holds the workId while the record is unfinished and
        // NULL once it is terminal, so SQLite allows many terminal records per work.
        Index(value = ["activeKey"], unique = true),
    ],
)
@Serializable
data class ReadingRecordEntity(
    @PrimaryKey val id: String,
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
    val activeKey: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "reading_sessions",
    foreignKeys = [
        ForeignKey(
            entity = ReadingRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["readingRecordId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("readingRecordId"),
        Index("sessionDate"),
        Index("state"),
        // Nullable unique key: "GLOBAL" while a timer is open, NULL when closed.
        // The database therefore guarantees at most one open timer.
        Index(value = ["openTimerKey"], unique = true),
    ],
)
@Serializable
data class ReadingSessionEntity(
    @PrimaryKey val id: String,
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
    val openTimerKey: String?,
    val createdAt: Long,
    val updatedAt: Long,
)
