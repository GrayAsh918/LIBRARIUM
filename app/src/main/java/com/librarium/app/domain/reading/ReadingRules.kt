package com.librarium.app.domain.reading

import com.librarium.app.domain.model.ReadingStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Pure reading rules. They are deliberately independent from Android and Room so they can
 * be covered by fast JVM tests.
 */
object ReadingRules {

    private val allowedTransitions: Map<ReadingStatus, Set<ReadingStatus>> = mapOf(
        ReadingStatus.PLANNED to setOf(
            ReadingStatus.IN_PROGRESS,
            ReadingStatus.ABANDONED,
        ),
        ReadingStatus.IN_PROGRESS to setOf(
            ReadingStatus.PAUSED,
            ReadingStatus.COMPLETED,
            ReadingStatus.ABANDONED,
        ),
        ReadingStatus.PAUSED to setOf(
            ReadingStatus.IN_PROGRESS,
            ReadingStatus.COMPLETED,
            ReadingStatus.ABANDONED,
        ),
        // Terminal statuses require a new reading record for a re-read.
        ReadingStatus.COMPLETED to emptySet(),
        ReadingStatus.ABANDONED to emptySet(),
    )

    fun canTransition(from: ReadingStatus?, to: ReadingStatus): Boolean {
        if (from == null) return true
        if (from == to) return true
        return allowedTransitions[from]?.contains(to) == true
    }

    fun requiresStartDate(status: ReadingStatus): Boolean = status != ReadingStatus.PLANNED

    fun requiresCompletionDate(status: ReadingStatus): Boolean = status == ReadingStatus.COMPLETED

    /**
     * Inclusive number of local calendar days between the start and completion dates.
     * Returns null when dates are missing or the record is inconsistent, so callers can
     * ask the user to correct it instead of showing a negative value.
     */
    fun inclusiveCalendarDays(start: LocalDate?, end: LocalDate?): Long? {
        if (start == null || end == null) return null
        if (end.isBefore(start)) return null
        return ChronoUnit.DAYS.between(start, end) + 1
    }

    fun parseLocalDate(value: String?): LocalDate? =
        value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** Sums completed session durations only; open sessions are never included. */
    fun activeSeconds(durations: Iterable<Long>): Long = durations.sum()
}

data class TimerSnapshot(
    val startedAtEpochMs: Long,
    val startedElapsedRealtimeMs: Long?,
    val bootCountAtStart: Long?,
    val nowEpochMs: Long,
    val nowElapsedRealtimeMs: Long,
    val bootCountNow: Long?,
)

enum class TimerAnomaly { REBOOT_DETECTED, CLOCK_CHANGED, MONOTONIC_MISSING, NEGATIVE_ELAPSED }

data class TimerEvaluation(
    val elapsedSeconds: Long,
    val anomaly: TimerAnomaly?,
) {
    val requiresConfirmation: Boolean get() = anomaly != null
}

object TimerRules {

    /** Difference above which wall clock and monotonic clock are considered inconsistent. */
    const val CLOCK_TOLERANCE_MS = 60_000L

    fun evaluate(snapshot: TimerSnapshot): TimerEvaluation {
        val monotonicStart = snapshot.startedElapsedRealtimeMs
        val wallElapsed = snapshot.nowEpochMs - snapshot.startedAtEpochMs
        val wallSeconds = (wallElapsed / 1000L).coerceAtLeast(0L)

        if (monotonicStart == null) {
            return TimerEvaluation(elapsedSeconds = wallSeconds, anomaly = TimerAnomaly.MONOTONIC_MISSING)
        }

        if (snapshot.bootCountAtStart != null &&
            snapshot.bootCountNow != null &&
            snapshot.bootCountAtStart != snapshot.bootCountNow
        ) {
            return TimerEvaluation(elapsedSeconds = wallSeconds, anomaly = TimerAnomaly.REBOOT_DETECTED)
        }

        if (snapshot.nowElapsedRealtimeMs < monotonicStart) {
            return TimerEvaluation(elapsedSeconds = wallSeconds, anomaly = TimerAnomaly.REBOOT_DETECTED)
        }

        val monotonicElapsed = snapshot.nowElapsedRealtimeMs - monotonicStart
        if (abs(monotonicElapsed - wallElapsed) > CLOCK_TOLERANCE_MS) {
            return TimerEvaluation(
                elapsedSeconds = (monotonicElapsed / 1000L).coerceAtLeast(0L),
                anomaly = TimerAnomaly.CLOCK_CHANGED,
            )
        }

        return TimerEvaluation(
            elapsedSeconds = (monotonicElapsed / 1000L).coerceAtLeast(0L),
            anomaly = null,
        )
    }
}
