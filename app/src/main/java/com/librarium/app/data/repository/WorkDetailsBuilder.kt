package com.librarium.app.data.repository

import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.EditionEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.domain.model.ReadingRecordWithSessions
import com.librarium.app.domain.model.WorkDetails

internal object WorkDetailsBuilder {

    fun build(
        work: WorkEntity,
        authors: List<AuthorEntity>,
        editions: List<EditionEntity>,
        groupings: GroupingData,
        reading: ReadingData,
        cover: CoverEntity?,
    ): WorkDetails {
        val records = reading.records
            .filter { it.workId == work.id }
            .sortedByDescending { it.updatedAt }
            .map { record ->
                ReadingRecordWithSessions(
                    record = record.toDomain(),
                    sessions = reading.sessions
                        .filter { it.readingRecordId == record.id }
                        .sortedWith(
                            compareByDescending<com.librarium.app.data.local.entity.ReadingSessionEntity> { it.sessionDate }
                                .thenByDescending { it.createdAt },
                        )
                        .map { it.toDomain() },
                )
            }
        return WorkDetails(
            work = work.toDomain(),
            authors = authors.map { it.toDomain() },
            editions = editions.map { it.toDomain() },
            cover = cover?.toDomain(),
            seriesMemberships = SummaryBuilder.seriesMembershipsFor(work.id, groupings),
            collectionMemberships = SummaryBuilder.collectionMembershipsFor(work.id, groupings),
            records = records,
        )
    }
}
