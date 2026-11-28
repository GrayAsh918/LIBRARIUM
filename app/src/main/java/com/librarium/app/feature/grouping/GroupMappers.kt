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
    coverPath = storage.absolutePath(cover?.thumbnailRelativePath ?: cover?.relativePath),
    completedWorks = completedWorks,
    totalWorks = members.size,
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
        )
    },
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
        )
    },
)
