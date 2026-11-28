package com.librarium.app.data.repository

import com.librarium.app.data.mapper.toDomain
import com.librarium.app.domain.model.CollectionMembership
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SeriesMembership
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.Work
import com.librarium.app.domain.model.WorkSummary
import com.librarium.app.domain.model.isOpen

internal object SummaryBuilder {

    fun buildSummaries(
        core: CoreData,
        groupings: GroupingData,
        reading: ReadingData,
    ): List<WorkSummary> {
        val authorNames = core.authors.associate { it.id to it.displayName }
        val authorsByWork = core.workAuthors
            .sortedBy { it.position }
            .groupBy { it.workId }

        val seriesNames = groupings.series.associate { it.id to it.name }
        val seriesByWork = groupings.seriesWorks.groupBy { it.workId }

        val collectionTitles = groupings.collections.associate { it.id to it.title }
        val collectionsByWork = groupings.collectionItems.groupBy { it.workId }

        val recordsByWork = reading.records.groupBy { it.workId }
        val completedSessionsByRecord = reading.sessions
            .filter { it.state == SessionState.COMPLETED }
            .groupBy { it.readingRecordId }
        val openRecordIdsWithTimer = reading.sessions
            .filter { it.state == SessionState.OPEN }
            .map { it.readingRecordId }
            .toSet()

        return core.works.map { work ->
            val workRecords = recordsByWork[work.id].orEmpty().sortedByDescending { it.updatedAt }
            val latest = workRecords.firstOrNull()
            val active = workRecords.firstOrNull { it.status.isOpen }
            val activeSeconds = workRecords.sumOf { record ->
                completedSessionsByRecord[record.id].orEmpty().sumOf { it.durationSeconds }
            }
            WorkSummary(
                work = work.toDomain(),
                cover = core.covers.firstOrNull { it.id == work.coverId }?.toDomain(),
                authorNames = authorsByWork[work.id]
                    .orEmpty()
                    .mapNotNull { authorNames[it.authorId] }
                    .joinToString(", "),
                seriesNames = seriesByWork[work.id]
                    .orEmpty()
                    .mapNotNull { seriesNames[it.seriesId] }
                    .distinct()
                    .sorted(),
                collectionNames = collectionsByWork[work.id]
                    .orEmpty()
                    .mapNotNull { collectionTitles[it.collectionId] }
                    .distinct()
                    .sorted(),
                latestStatus = latest?.status,
                latestFormat = latest?.format,
                activeRecord = active?.toDomain(),
                activeTimeSeconds = activeSeconds,
                lastActivityAt = maxOf(latest?.updatedAt ?: 0L, work.updatedAt),
                completedRecordCount = workRecords.count { it.status == ReadingStatus.COMPLETED },
                hasOpenTimer = workRecords.any { it.id in openRecordIdsWithTimer },
            )
        }
    }

    fun seriesMembershipsFor(
        workId: String,
        groupings: GroupingData,
    ): List<SeriesMembership> {
        val seriesById = groupings.series.associateBy { it.id }
        return groupings.seriesWorks
            .filter { it.workId == workId }
            .mapNotNull { link ->
                val series = seriesById[link.seriesId] ?: return@mapNotNull null
                SeriesMembership(
                    series = series.toDomain(),
                    position = link.position,
                    positionLabel = link.positionLabel,
                )
            }
            .sortedBy { it.position ?: Double.MAX_VALUE }
    }

    fun collectionMembershipsFor(
        workId: String,
        groupings: GroupingData,
    ): List<CollectionMembership> {
        val collectionsById = groupings.collections.associateBy { it.id }
        return groupings.collectionItems
            .filter { it.workId == workId }
            .sortedBy { it.position }
            .mapNotNull { item ->
                val collection = collectionsById[item.collectionId] ?: return@mapNotNull null
                CollectionMembership(collection.toDomain(), item.position)
            }
    }

    fun activeTimeForWork(workId: String, reading: ReadingData): Long {
        val recordIds = reading.records.filter { it.workId == workId }.map { it.id }.toSet()
        return reading.sessions
            .filter { it.readingRecordId in recordIds && it.state == SessionState.COMPLETED }
            .sumOf { it.durationSeconds }
    }

    fun formatOf(record: com.librarium.app.data.local.entity.ReadingRecordEntity): ReadingFormat = record.format

    fun domainRecord(entity: com.librarium.app.data.local.entity.ReadingRecordEntity): ReadingRecord = entity.toDomain()

    fun domainWork(entity: com.librarium.app.data.local.entity.WorkEntity): Work = entity.toDomain()
}
