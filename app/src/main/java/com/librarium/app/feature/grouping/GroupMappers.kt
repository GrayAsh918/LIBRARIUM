package com.librarium.app.feature.grouping

import com.librarium.app.core.images.CoverStorage
import com.librarium.app.domain.model.CollectionDetails
import com.librarium.app.domain.model.SeriesDetails

internal fun SeriesDetails.toGroupUi(storage: CoverStorage): GroupDetailUi = GroupDetailUi(
    loading = false,
    kind = GroupKind.SERIES,
    id = series.id,
    title = series.name,
    description = series.description,
    coverPath = storage.absolutePath(
        cover?.thumbnailRelativePath ?: cover?.relativePath
            ?: catalogueItems.firstOrNull { it.cover != null }?.cover?.let {
                it.thumbnailRelativePath ?: it.relativePath
            },
    ),
    completedWorks = completedWorks,
    totalWorks = totalWorks,
    inLibraryWorks = inLibraryWorks,
    activeSeconds = activeTimeSeconds,
    members = members.map {
        GroupMemberUi(
            workId = it.work.id,
            title = it.work.title,
            authors = it.authorNames,
            positionLabel = it.positionLabel,
            completed = it.completed,
            activeRecordId = it.activeRecordId,
            activeTimeSeconds = it.activeSeconds,
            year = it.work.publicationYear,
        )
    },
    catalogueItems = catalogueItems.map { item ->
        GroupCatalogueItemUi(
            id = item.id,
            workId = item.workId,
            title = item.title,
            originalTitle = item.originalTitle,
            authors = item.authors,
            positionLabel = item.positionLabel,
            year = item.year,
            coverPath = storage.absolutePath(
                item.cover?.thumbnailRelativePath ?: item.cover?.relativePath,
            ),
            inLibrary = item.inLibrary,
            readingStatus = item.readingStatus,
            readingFormat = item.readingFormat,
            completed = item.completed,
            status = item.status,
        )
    },
    syncStatus = series.syncStatus,
    lastSyncedAt = series.lastSyncedAt,
    hasExternalCatalogue = series.externalId != null,
)

internal fun CollectionDetails.toGroupUi(storage: CoverStorage): GroupDetailUi = GroupDetailUi(
    loading = false,
    kind = GroupKind.COLLECTION,
    id = collection.id,
    title = collection.title,
    description = collection.description,
    coverPath = storage.absolutePath(cover?.thumbnailRelativePath ?: cover?.relativePath),
    completedWorks = completedWorks,
    totalWorks = members.size,
    inLibraryWorks = members.size,
    activeSeconds = activeTimeSeconds,
    members = members.map {
        GroupMemberUi(
            workId = it.work.id,
            title = it.work.title,
            authors = it.authorNames,
            positionLabel = it.positionLabel,
            completed = it.completed,
            activeRecordId = it.activeRecordId,
            activeTimeSeconds = it.activeSeconds,
            year = it.work.publicationYear,
        )
    },
)
