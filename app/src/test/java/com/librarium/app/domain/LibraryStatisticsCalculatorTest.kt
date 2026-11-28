package com.librarium.app.domain

import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.statistics.CollectionItemLink
import com.librarium.app.domain.statistics.LibraryStatisticsCalculator
import com.librarium.app.domain.statistics.SeriesWorkLink
import com.librarium.app.domain.statistics.StatisticsInput
import com.librarium.app.domain.statistics.WorkAuthorLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LibraryStatisticsCalculatorTest {

    private val today = LocalDate.of(2026, 11, 28)

    @Test
    fun `re-reads increase record count but not unique works`() {
        val input = StatisticsInput(
            works = listOf(Fixtures.work("a", "Амбер"), Fixtures.work("b", "Дюна")),
            authors = listOf(com.librarium.app.domain.model.Author("author1", "Роджер Желязны")),
            workAuthors = listOf(WorkAuthorLink("a", "author1")),
            records = listOf(
                Fixtures.record("r1", "a", ReadingStatus.COMPLETED, completed = "2026-11-05"),
                Fixtures.record("r2", "a", ReadingStatus.COMPLETED, started = "2026-11-20", completed = "2026-11-22"),
                Fixtures.record("r3", "b", ReadingStatus.COMPLETED, completed = "2026-10-01"),
                Fixtures.record("r4", "b", ReadingStatus.IN_PROGRESS, started = "2026-11-27"),
            ),
            sessions = listOf(Fixtures.session("s1", "r1", 3_600), Fixtures.session("s2", "r2", 1_800)),
        )
        val result = LibraryStatisticsCalculator.calculate(input, today, Fixtures.zone)
        assertEquals(2, result.uniqueCompletedWorks)
        assertEquals(3, result.completedRecords)
        assertEquals(5_400L, result.totalActiveSeconds)
        assertEquals(1_800L, result.averageActiveSecondsPerCompletedEbookRecord)
        assertEquals(2, result.completedThisMonth)
        assertEquals(3, result.completedThisYear)
        assertEquals(1, result.activeRecords)
        assertEquals("Роджер Желязны", result.authors.first().name)
    }

    @Test
    fun `open sessions are excluded from active time`() {
        val input = StatisticsInput(
            works = listOf(Fixtures.work("a", "Амбер")),
            records = listOf(Fixtures.record("r1", "a", ReadingStatus.IN_PROGRESS)),
            sessions = listOf(
                Fixtures.session("s1", "r1", 600),
                Fixtures.session("s2", "r1", 0, SessionState.OPEN),
            ),
        )
        val result = LibraryStatisticsCalculator.calculate(input, today, Fixtures.zone)
        assertEquals(600L, result.totalActiveSeconds)
        assertNull(result.averageActiveSecondsPerCompletedEbookRecord)
    }

    @Test
    fun `calendar duration skips invalid date ranges`() {
        val input = StatisticsInput(
            works = listOf(Fixtures.work("a", "Амбер"), Fixtures.work("b", "Дюна")),
            records = listOf(
                Fixtures.record("r1", "a", ReadingStatus.COMPLETED, started = "2026-11-01", completed = "2026-11-05"),
                Fixtures.record("r2", "b", ReadingStatus.COMPLETED, started = "2026-11-10", completed = "2026-11-10"),
                Fixtures.record("r3", "a", ReadingStatus.COMPLETED, started = "2026-11-20", completed = "2026-11-01"),
            ),
        )
        val result = LibraryStatisticsCalculator.calculate(input, today, Fixtures.zone)
        assertEquals(3.0, result.averageCalendarDays ?: 0.0, 0.001)
    }


    @Test
    fun `series and collection progress use distinct works`() {
        val input = StatisticsInput(
            works = listOf(Fixtures.work("a", "Амбер"), Fixtures.work("b", "Дюна")),
            records = listOf(
                Fixtures.record("r1", "a", ReadingStatus.COMPLETED, completed = "2026-11-05"),
                Fixtures.record("r2", "a", ReadingStatus.COMPLETED, completed = "2026-11-06"),
            ),
            series = listOf(Fixtures.series("s1", "Амбер")),
            seriesWorks = listOf(
                SeriesWorkLink("s1", "a"),
                SeriesWorkLink("s1", "b"),
                SeriesWorkLink("s1", "a"),
            ),
            collections = listOf(Fixtures.collection("c1", "Сборник")),
            collectionItems = listOf(CollectionItemLink("c1", "a")),
        )
        val result = LibraryStatisticsCalculator.calculate(input, today, Fixtures.zone)
        assertEquals(2, result.series.first().totalWorks)
        assertEquals(1, result.series.first().completedWorks)
        assertEquals(1, result.collections.first().totalWorks)
        assertEquals(1, result.collections.first().completedWorks)
    }

    @Test
    fun `audiobook completed records never get listening time`() {
        val input = StatisticsInput(
            works = listOf(Fixtures.work("a", "Амбер")),
            records = listOf(
                Fixtures.record(
                    "r1",
                    "a",
                    ReadingStatus.COMPLETED,
                    format = ReadingFormat.AUDIO,
                    completed = "2026-11-05",
                ),
            ),
            sessions = emptyList(),
        )
        val result = LibraryStatisticsCalculator.calculate(input, today, Fixtures.zone)
        assertEquals(0L, result.totalActiveSeconds)
        assertNull(result.averageActiveSecondsPerCompletedEbookRecord)
        assertEquals(1, result.formats.first { it.format == ReadingFormat.AUDIO }.completedRecords)
        assertEquals(0, result.formats.first { it.format == ReadingFormat.EBOOK }.completedRecords)
    }

    @Test
    fun `empty library produces zeroed statistics`() {
        val result = LibraryStatisticsCalculator.calculate(StatisticsInput(), today, Fixtures.zone)
        assertEquals(0, result.totalWorks)
        assertEquals(0, result.completedRecords)
        assertEquals(0, result.uniqueCompletedWorks)
        assertEquals(0L, result.totalActiveSeconds)
        assertNull(result.averageCalendarDays)
        assertEquals(12, result.monthlyCompletions.size)
        assertEquals(YearMonth.of(2026, 11), result.monthlyCompletions.last().yearMonth)
    }
}
