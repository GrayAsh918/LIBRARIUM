package com.librarium.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.librarium.app.domain.model.EditionFormat
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.WorkType
import kotlinx.serialization.Serializable

@Entity(
    tableName = "covers",
    indices = [Index("sha256")],
)
@Serializable
data class CoverEntity(
    @PrimaryKey val id: String,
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

@Entity(
    tableName = "works",
    foreignKeys = [
        ForeignKey(
            entity = CoverEntity::class,
            parentColumns = ["id"],
            childColumns = ["coverId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("title"), Index("sortTitle"), Index("coverId")],
)
@Serializable
data class WorkEntity(
    @PrimaryKey val id: String,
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

@Entity(
    tableName = "authors",
    indices = [Index(value = ["normalizedName"], unique = true), Index("displayName")],
)
@Serializable
data class AuthorEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val normalizedName: String,
)

@Entity(
    tableName = "work_authors",
    primaryKeys = ["workId", "authorId"],
    foreignKeys = [
        ForeignKey(
            entity = WorkEntity::class,
            parentColumns = ["id"],
            childColumns = ["workId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AuthorEntity::class,
            parentColumns = ["id"],
            childColumns = ["authorId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("authorId")],
)
@Serializable
data class WorkAuthorEntity(
    val workId: String,
    val authorId: String,
    val position: Int,
)

@Entity(
    tableName = "editions",
    foreignKeys = [
        ForeignKey(
            entity = WorkEntity::class,
            parentColumns = ["id"],
            childColumns = ["workId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workId"), Index("isbn10"), Index("isbn13")],
)
@Serializable
data class EditionEntity(
    @PrimaryKey val id: String,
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

@Entity(
    tableName = "external_references",
    primaryKeys = ["provider", "externalId"],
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
    indices = [Index("workId"), Index("editionId")],
)
@Serializable
data class ExternalReferenceEntity(
    val provider: ExternalProvider,
    val externalId: String,
    val id: String,
    val workId: String,
    val editionId: String?,
    val externalUrl: String?,
    val lastFetchedAt: Long?,
)
