package com.librarium.app.domain

import com.librarium.app.domain.model.Collection
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingSession
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.SessionEntryMode
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.Work
import com.librarium.app.domain.model.WorkType
import java.time.ZoneId

/** Small builders shared by JVM tests. */
object Fixtures {

    val zone: ZoneId = ZoneId.of("Europe/Moscow")

    fun work(id: String, title: String) = Work(
        id = id,
        title = title,
        subtitle = null,
        description = null,
        publicationYear = null,
        languageCode = null,
        workType = WorkType.NOVEL,
        pageCount = null,
        sortTitle = title.lowercase(),
        coverId = null,
        createdAt = 0,
        updatedAt = 0,
    )

    fun record(
        id: String,
        workId: String,
        status: ReadingStatus,
        format: ReadingFormat = ReadingFormat.EBOOK,
        started: String? = "2026-11-01",
        completed: String? = null,
    ) = ReadingRecord(
        id = id,
        workId = workId,
        editionId = null,
        format = format,
        status = status,
        startedAtEpochMs = null,
        completedAtEpochMs = null,
        startedLocalDate = started,
        startedZoneId = zone.id,
        completedLocalDate = completed,
        completedZoneId = if (completed != null) zone.id else null,
        createdAt = 0,
        updatedAt = 0,
    )

    fun session(
        id: String,
        recordId: String,
        seconds: Long,
        state: SessionState = SessionState.COMPLETED,
    ) = ReadingSession(
        id = id,
        readingRecordId = recordId,
        entryMode = SessionEntryMode.MANUAL,
        state = state,
        startedAtEpochMs = null,
        endedAtEpochMs = null,
        sessionDate = "2026-11-10",
        zoneId = zone.id,
        durationSeconds = seconds,
        startedElapsedRealtimeMs = null,
        bootCountAtStart = null,
        createdAt = 0,
        updatedAt = 0,
    )

    fun series(id: String, name: String) = Series(
        id = id,
        name = name,
        description = null,
        coverId = null,
        createdAt = 0,
        updatedAt = 0,
    )

    fun collection(id: String, title: String) = Collection(
        id = id,
        title = title,
        description = null,
        editorOrAuthor = null,
        publisher = null,
        publicationYear = null,
        isbn = null,
        coverId = null,
        createdAt = 0,
        updatedAt = 0,
    )
}
