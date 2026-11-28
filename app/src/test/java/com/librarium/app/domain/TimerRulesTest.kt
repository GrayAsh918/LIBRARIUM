package com.librarium.app.domain

import com.librarium.app.domain.reading.TimerAnomaly
import com.librarium.app.domain.reading.TimerRules
import com.librarium.app.domain.reading.TimerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerRulesTest {

    private fun snapshot(
        startedWall: Long = 1_000_000L,
        startedElapsed: Long? = 10_000L,
        bootAtStart: Long? = 7L,
        nowWall: Long = 1_000_000L,
        nowElapsed: Long = 10_000L,
        bootNow: Long? = 7L,
    ) = TimerSnapshot(
        startedAtEpochMs = startedWall,
        startedElapsedRealtimeMs = startedElapsed,
        bootCountAtStart = bootAtStart,
        nowEpochMs = nowWall,
        nowElapsedRealtimeMs = nowElapsed,
        bootCountNow = bootNow,
    )

    @Test
    fun `monotonic clock drives a normal timer`() {
        val evaluation = TimerRules.evaluate(
            snapshot(nowElapsed = 10_000L + 125_000L, nowWall = 1_000_000L + 125_000L),
        )
        assertEquals(125L, evaluation.elapsedSeconds)
        assertNull(evaluation.anomaly)
    }

    @Test
    fun `reboot is detected and requires confirmation`() {
        val evaluation = TimerRules.evaluate(
            snapshot(nowElapsed = 5_000L, bootNow = 8L, nowWall = 1_060_000L),
        )
        assertTrue(evaluation.requiresConfirmation)
        assertEquals(TimerAnomaly.REBOOT_DETECTED, evaluation.anomaly)
    }

    @Test
    fun `wall clock jump is detected`() {
        val evaluation = TimerRules.evaluate(
            snapshot(nowElapsed = 20_000L, nowWall = 1_000_000L + 900_000L),
        )
        assertTrue(evaluation.requiresConfirmation)
        assertEquals(TimerAnomaly.CLOCK_CHANGED, evaluation.anomaly)
    }

    @Test
    fun `missing monotonic marker is treated as anomaly`() {
        val evaluation = TimerRules.evaluate(
            snapshot(startedElapsed = null, nowWall = 1_060_000L),
        )
        assertTrue(evaluation.requiresConfirmation)
        assertEquals(TimerAnomaly.MONOTONIC_MISSING, evaluation.anomaly)
        assertEquals(60L, evaluation.elapsedSeconds)
    }

    @Test
    fun `negative monotonic elapsed is treated as reboot`() {
        val evaluation = TimerRules.evaluate(snapshot(nowElapsed = 1_000L, nowWall = 1_030_000L))
        assertTrue(evaluation.requiresConfirmation)
        assertEquals(TimerAnomaly.REBOOT_DETECTED, evaluation.anomaly)
        assertEquals(30L, evaluation.elapsedSeconds)
    }

    @Test
    fun `clock drift below tolerance is accepted`() {
        val evaluation = TimerRules.evaluate(
            snapshot(nowElapsed = 130_000L, nowWall = 1_000_000L + 145_000L),
        )
        assertNull(evaluation.anomaly)
        assertEquals(120L, evaluation.elapsedSeconds)
    }
}
