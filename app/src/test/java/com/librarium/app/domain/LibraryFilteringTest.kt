package com.librarium.app.domain

import com.librarium.app.domain.library.LibraryFiltering
import com.librarium.app.domain.model.LibraryFilterState
import com.librarium.app.domain.model.LibrarySort
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.Work
import com.librarium.app.domain.model.WorkSummary
import com.librarium.app.domain.model.WorkType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LibraryFilteringTest {

    private fun summary(
        id: String,
        title: String,
        authors: String,
        series: List<String> = emptyList(),
        collections: List<String> = emptyList(),
        status: ReadingStatus? = null,
    ): WorkSummary {
        val work = Work(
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
        val active = status?.let {
            ReadingRecord(
                id = "record-$id",
                workId = id,
                editionId = null,
                format = ReadingFormat.EBOOK,
                status = it,
                startedAtEpochMs = null,
                completedAtEpochMs = null,
                startedLocalDate = null,
                startedZoneId = null,
                completedLocalDate = null,
                completedZoneId = null,
                createdAt = 0,
                updatedAt = 0,
            )
        }
        return WorkSummary(
            work = work,
            authorNames = authors,
            seriesNames = series,
            collectionNames = collections,
            latestStatus = status,
            latestFormat = ReadingFormat.EBOOK,
            activeRecord = active,
            activeTimeSeconds = 0,
            lastActivityAt = 0,
            completedRecordCount = 0,
            hasOpenTimer = false,
        )
    }

    private val items = listOf(
        summary("1", "Девять принцев Амбера", "Роджер Желязны", series = listOf("Хроники Амбера")),
        summary("2", "Дюна", "Фрэнк Герберт", status = ReadingStatus.COMPLETED),
        summary("3", "Сильмариллион", "Дж. Р. Р. Толкин", collections = listOf("Легендариум")),
    )

    @Test
    fun `search matches title author series and collection`() {
        assertEquals(1, LibraryFiltering.apply(items, LibraryFilterState(query = "принцев")).size)
        assertEquals(1, LibraryFiltering.apply(items, LibraryFilterState(query = "толкин")).size)
        assertEquals(1, LibraryFiltering.apply(items, LibraryFilterState(query = "хроники")).size)
        assertEquals(1, LibraryFiltering.apply(items, LibraryFilterState(query = "легендариум")).size)
    }

    @Test
    fun `status filter keeps only matching works`() {
        val completed = LibraryFiltering.apply(
            items,
            LibraryFilterState(status = ReadingStatus.COMPLETED),
        )
        assertEquals(listOf("2"), completed.map { it.work.id })
    }

    @Test
    fun `sort by title is locale aware`() {
        val sorted = LibraryFiltering.apply(
            items,
            LibraryFilterState(sort = LibrarySort.TITLE),
            Locale("ru"),
        )
        assertEquals(listOf("1", "2", "3"), sorted.map { it.work.id })
    }

    @Test
    fun `empty query returns everything`() {
        val all = LibraryFiltering.apply(items, LibraryFilterState())
        assertEquals(3, all.size)
        assertTrue(all.isNotEmpty())
    }
}
