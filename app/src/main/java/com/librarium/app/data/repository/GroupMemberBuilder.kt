package com.librarium.app.data.repository

import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.domain.model.GroupMember
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.isOpen

internal object GroupMemberBuilder {

    fun build(
        work: WorkEntity,
        core: CoreData,
        reading: ReadingData,
        positionLabel: String?,
    ): GroupMember {
        val authorNames = core.authors.associate { it.id to it.displayName }
        val authors = core.workAuthors
            .filter { it.workId == work.id }
            .sortedBy { it.position }
            .mapNotNull { authorNames[it.authorId] }
            .joinToString(", ")

        val records = reading.records.filter { it.workId == work.id }
        val recordIds = records.map { it.id }.toSet()
        val completed = records.any { it.status == ReadingStatus.COMPLETED }
        val active = records
            .map { it.toDomain() }
            .filter { it.status.isOpen }
            .maxByOrNull { it.updatedAt }
        val activeSeconds = reading.sessions
            .filter { it.readingRecordId in recordIds && it.state == SessionState.COMPLETED }
            .sumOf { it.durationSeconds }

        return GroupMember(
            work = work.toDomain(),
            authorNames = authors,
            positionLabel = positionLabel,
            completed = completed,
            activeSeconds = activeSeconds,
            activeRecordId = active?.id,
            activeRecordStatus = active?.status,
        )
    }

    fun activeRecord(records: List<ReadingRecord>): ReadingRecord? =
        records.filter { it.status.isOpen }.maxByOrNull { it.updatedAt }
}
