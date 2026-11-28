package com.librarium.app.data.mapper

import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CollectionEntity
import com.librarium.app.data.local.entity.CollectionItemEntity
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.EditionEntity
import com.librarium.app.data.local.entity.ExternalReferenceEntity
import com.librarium.app.data.local.entity.ReadingRecordEntity
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.local.entity.WorkAuthorEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.domain.model.Author
import com.librarium.app.domain.model.Collection
import com.librarium.app.domain.model.Cover
import com.librarium.app.domain.model.CoverDraft
import com.librarium.app.domain.model.Edition
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingSession
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.Work

fun WorkEntity.toDomain(): Work = Work(
    id = id,
    title = title,
    subtitle = subtitle,
    description = description,
    publicationYear = publicationYear,
    languageCode = languageCode,
    workType = workType,
    pageCount = pageCount,
    sortTitle = sortTitle,
    coverId = coverId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun AuthorEntity.toDomain(): Author = Author(id = id, displayName = displayName)

fun WorkAuthorEntity.toDomain(): Pair<String, String> = workId to authorId

fun EditionEntity.toDomain(): Edition = Edition(
    id = id,
    workId = workId,
    title = title,
    publisher = publisher,
    publicationYear = publicationYear,
    isbn10 = isbn10,
    isbn13 = isbn13,
    languageCode = languageCode,
    pageCount = pageCount,
    formatHint = formatHint,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun CoverEntity.toDomain(): Cover = Cover(
    id = id,
    relativePath = relativePath,
    thumbnailRelativePath = thumbnailRelativePath,
    mimeType = mimeType,
    width = width,
    height = height,
    sha256 = sha256,
    sourceProvider = sourceProvider,
    sourceUrl = sourceUrl,
    createdAt = createdAt,
)

fun CoverDraft.toEntity(id: String, createdAt: Long): CoverEntity = CoverEntity(
    id = id,
    relativePath = relativePath,
    thumbnailRelativePath = thumbnailRelativePath,
    mimeType = mimeType,
    width = width,
    height = height,
    sha256 = sha256,
    sourceProvider = sourceProvider,
    sourceUrl = sourceUrl,
    createdAt = createdAt,
)

fun SeriesEntity.toDomain(): Series = Series(
    id = id,
    name = name,
    description = description,
    coverId = coverId,
    createdAt = createdAt,
    updatedAt = updatedAt,
    provider = provider,
    externalId = externalId,
    syncStatus = syncStatus,
    lastSyncedAt = lastSyncedAt,
    lastSyncAttemptAt = lastSyncAttemptAt,
)

fun SeriesWorkEntity.toDomain(): Triple<String, String, Double?> = Triple(seriesId, workId, position)

fun CollectionEntity.toDomain(): Collection = Collection(
    id = id,
    title = title,
    description = description,
    editorOrAuthor = editorOrAuthor,
    publisher = publisher,
    publicationYear = publicationYear,
    isbn = isbn,
    coverId = coverId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun CollectionItemEntity.toDomain(): Pair<String, String> = collectionId to workId

fun ReadingRecordEntity.toDomain(): ReadingRecord = ReadingRecord(
    id = id,
    workId = workId,
    editionId = editionId,
    format = format,
    status = status,
    startedAtEpochMs = startedAtEpochMs,
    completedAtEpochMs = completedAtEpochMs,
    startedLocalDate = startedLocalDate,
    startedZoneId = startedZoneId,
    completedLocalDate = completedLocalDate,
    completedZoneId = completedZoneId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ReadingSessionEntity.toDomain(): ReadingSession = ReadingSession(
    id = id,
    readingRecordId = readingRecordId,
    entryMode = entryMode,
    state = state,
    startedAtEpochMs = startedAtEpochMs,
    endedAtEpochMs = endedAtEpochMs,
    sessionDate = sessionDate,
    zoneId = zoneId,
    durationSeconds = durationSeconds,
    startedElapsedRealtimeMs = startedElapsedRealtimeMs,
    bootCountAtStart = bootCountAtStart,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ReadingRecord.activeKey(): String? =
    if (status == ReadingStatus.PLANNED || status == ReadingStatus.IN_PROGRESS || status == ReadingStatus.PAUSED) {
        workId
    } else {
        null
    }

