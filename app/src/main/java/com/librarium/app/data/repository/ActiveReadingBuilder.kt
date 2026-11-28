package com.librarium.app.data.repository

import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.domain.model.ActiveReadingItem
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.isOpen

internal object ActiveReadingBuilder {

    fun build(
        core: CoreData,
        reading: ReadingData,
        covers: List<CoverEntity>,
    ): List<ActiveReadingItem> {
        val authorsByWork = core.workAuthors.groupBy { it.workId }
        val authorNames = core.authors.associate { it.id to it.displayName }
        val worksById = core.works.associateBy { it.id }
        return reading.records
            .filter { it.status.isOpen }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { record ->
                val work = worksById[record.workId] ?: return@mapNotNull null
                val recordSessions = reading.sessions.filter { it.readingRecordId == record.id }
                ActiveReadingItem(
                    record = record.toDomain(),
                    work = work.toDomain(),
                    authorNames = authorsByWork[record.workId].orEmpty()
                        .sortedBy { it.position }
                        .mapNotNull { authorNames[it.authorId] }
                        .joinToString(", "),
                    cover = covers.firstOrNull { it.id == work.coverId }?.toDomain(),
                    activeTimeSeconds = recordSessions
                        .filter { it.state == SessionState.COMPLETED }
                        .sumOf { it.durationSeconds },
                    lastSessionDate = recordSessions.maxOfOrNull { it.sessionDate },
                )
            }
    }
}
