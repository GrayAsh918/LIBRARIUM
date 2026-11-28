package com.librarium.app.domain

import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.reading.ReadingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReadingRulesTest {

    @Test
    fun `planned can start or be abandoned`() {
        assertTrue(ReadingRules.canTransition(ReadingStatus.PLANNED, ReadingStatus.IN_PROGRESS))
        assertTrue(ReadingRules.canTransition(ReadingStatus.PLANNED, ReadingStatus.ABANDONED))
        assertFalse(ReadingRules.canTransition(ReadingStatus.PLANNED, ReadingStatus.COMPLETED))
    }

    @Test
    fun `in progress can pause complete or abandon`() {
        assertTrue(ReadingRules.canTransition(ReadingStatus.IN_PROGRESS, ReadingStatus.PAUSED))
        assertTrue(ReadingRules.canTransition(ReadingStatus.IN_PROGRESS, ReadingStatus.COMPLETED))
        assertTrue(ReadingRules.canTransition(ReadingStatus.IN_PROGRESS, ReadingStatus.ABANDONED))
    }

    @Test
    fun `paused can resume`() {
        assertTrue(ReadingRules.canTransition(ReadingStatus.PAUSED, ReadingStatus.IN_PROGRESS))
    }

    @Test
    fun `terminal statuses require a new record`() {
        assertFalse(ReadingRules.canTransition(ReadingStatus.COMPLETED, ReadingStatus.IN_PROGRESS))
        assertFalse(ReadingRules.canTransition(ReadingStatus.ABANDONED, ReadingStatus.PLANNED))
    }

    @Test
    fun `calendar duration is inclusive`() {
        val start = LocalDate.of(2026, 1, 1)
        val sameDay = LocalDate.of(2026, 1, 1)
        val threeDays = LocalDate.of(2026, 1, 3)
        assertEquals(1L, ReadingRules.inclusiveCalendarDays(start, sameDay))
        assertEquals(3L, ReadingRules.inclusiveCalendarDays(start, threeDays))
    }

    @Test
    fun `invalid date ranges do not invent a negative value`() {
        val start = LocalDate.of(2026, 2, 10)
        val earlier = LocalDate.of(2026, 2, 1)
        assertNull(ReadingRules.inclusiveCalendarDays(start, earlier))
        assertNull(ReadingRules.inclusiveCalendarDays(null, earlier))
        assertNull(ReadingRules.inclusiveCalendarDays(start, null))
    }

    @Test
    fun `local dates parse strictly`() {
        assertEquals(LocalDate.of(2026, 11, 28), ReadingRules.parseLocalDate("2026-11-28"))
        assertNull(ReadingRules.parseLocalDate("28.11.2026"))
        assertNull(ReadingRules.parseLocalDate(null))
    }

    @Test
    fun `completion date is required only for completed status`() {
        assertTrue(ReadingRules.requiresCompletionDate(ReadingStatus.COMPLETED))
        assertFalse(ReadingRules.requiresCompletionDate(ReadingStatus.PAUSED))
        assertTrue(ReadingRules.requiresStartDate(ReadingStatus.IN_PROGRESS))
        assertFalse(ReadingRules.requiresStartDate(ReadingStatus.PLANNED))
    }
}
