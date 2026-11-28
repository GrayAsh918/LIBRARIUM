package com.librarium.app.domain.statistics

import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.isOpen
import com.librarium.app.domain.reading.ReadingRules
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Pure statistics calculation. "Unique completed works" and "completed reading records"
 * stay separate metrics: re-reads increase the record count but never the work count.
 */
object LibraryStatisticsCalculator {

    private const val MONTHS_WINDOW = 12

    fun calculate(
        input: StatisticsInput,
        today: LocalDate,
        fallbackZone: ZoneId,
    ): LibraryStatistics {
        val completedRecords = input.records.filter { it.status == ReadingStatus.COMPLETED }
        val completedWorkIds = completedRecords.map { it.workId }.toSet()
        val sessionsByRecord = input.sessions
            .filter { it.state == SessionState.COMPLETED }
            .groupBy { it.readingRecordId }

        val totalActiveSeconds = input.sessions
            .filter { it.state == SessionState.COMPLETED }
            .sumOf { it.durationSeconds }

        val completedEbookRecords = completedRecords.filter { it.format == ReadingFormat.EBOOK }
        val averageActive = if (completedEbookRecords.isEmpty() || totalActiveSeconds == 0L) {
            null
        } else {
            totalActiveSeconds / completedEbookRecords.size
        }

        val calendarDays = completedRecords.mapNotNull { record ->
            ReadingRules.inclusiveCalendarDays(
                ReadingRules.parseLocalDate(record.startedLocalDate),
                ReadingRules.parseLocalDate(record.completedLocalDate),
            )
        }
        val averageCalendarDays = if (calendarDays.isEmpty()) null else calendarDays.average()

        val completionDates = completedRecords.mapNotNull { record ->
            record.completionDate(fallbackZone) ?: ReadingRules.parseLocalDate(record.startedLocalDate)
        }

        val months = (MONTHS_WINDOW - 1 downTo 0).map { back ->
            YearMonth.from(today).minusMonths(back.toLong())
        }

        val monthlyCompletions = months.map { month ->
            MonthlyValue(
                yearMonth = month,
                value = completionDates.count { YearMonth.from(it) == month }.toLong(),
            )
        }

        val sessionDates = input.sessions
            .filter { it.state == SessionState.COMPLETED }
            .mapNotNull { session ->
                ReadingRules.parseLocalDate(session.sessionDate)?.let { it to session.durationSeconds }
            }

        val monthlyActiveSeconds = months.map { month ->
            MonthlyValue(
                yearMonth = month,
                value = sessionDates.filter { YearMonth.from(it.first) == month }.sumOf { it.second },
            )
        }


        val authorNames = input.authors.associate { it.id to it.displayName }
        val authorsByWork = input.workAuthors.groupBy { it.workId }
        val authoredWorks = mutableMapOf<String, MutableSet<String>>()
        completedRecords.forEach { record ->
            authorsByWork[record.workId].orEmpty().forEach { link ->
                authoredWorks.getOrPut(link.authorId) { mutableSetOf() }.add(record.workId)
            }
        }
        val topAuthors = authoredWorks
            .mapNotNull { (authorId, workIds) ->
                val name = authorNames[authorId] ?: return@mapNotNull null
                AuthorStatistic(authorId, name, workIds.size)
            }
            .sortedWith(compareByDescending<AuthorStatistic> { it.completedWorks }.thenBy { it.name.lowercase() })
            .take(10)

        val formats = ReadingFormat.entries.map { format ->
            FormatStatistic(format, completedRecords.count { it.format == format })
        }

        fun completedWorksFor(workIds: Collection<String>): Int =
            workIds.toSet().count { it in completedWorkIds }

        fun activeSecondsFor(workIds: Collection<String>): Long {
            val distinct = workIds.toSet()
            return input.records
                .filter { it.workId in distinct }
                .sumOf { record -> sessionsByRecord[record.id].orEmpty().sumOf { it.durationSeconds } }
        }

        val seriesStats = input.series.map { series ->
            val workIds = input.seriesWorks.filter { it.seriesId == series.id }.map { it.workId }
            GroupStatistic(
                id = series.id,
                title = series.name,
                totalWorks = workIds.toSet().size,
                completedWorks = completedWorksFor(workIds),
                activeSeconds = activeSecondsFor(workIds),
            )
        }.sortedBy { it.title.lowercase() }

        val collectionStats = input.collections.map { collection ->
            val workIds = input.collectionItems.filter { it.collectionId == collection.id }.map { it.workId }
            GroupStatistic(
                id = collection.id,
                title = collection.title,
                totalWorks = workIds.toSet().size,
                completedWorks = completedWorksFor(workIds),
                activeSeconds = activeSecondsFor(workIds),
            )
        }.sortedBy { it.title.lowercase() }

        return LibraryStatistics(
            totalWorks = input.works.size,
            activeRecords = input.records.count { it.status.isOpen },
            completedRecords = completedRecords.size,
            uniqueCompletedWorks = completedWorkIds.size,
            completedThisMonth = completionDates.count { YearMonth.from(it) == YearMonth.from(today) },
            completedThisYear = completionDates.count { it.year == today.year },
            totalActiveSeconds = totalActiveSeconds,
            averageActiveSecondsPerCompletedEbookRecord = averageActive,
            averageCalendarDays = averageCalendarDays,
            monthlyCompletions = monthlyCompletions,
            monthlyActiveSeconds = monthlyActiveSeconds,
            authors = topAuthors,
            formats = formats,
            series = seriesStats,
            collections = collectionStats,
        )
    }

    private fun ReadingRecord.completionDate(fallbackZone: ZoneId): LocalDate? {
        ReadingRules.parseLocalDate(completedLocalDate)?.let { return it }
        val instant = completedAtEpochMs ?: return null
        val zone = completedZoneId
            ?.takeIf { it.isNotBlank() }
            ?.let { id -> runCatching { ZoneId.of(id) }.getOrNull() }
            ?: fallbackZone
        return Instant.ofEpochMilli(instant).atZone(zone).toLocalDate()
    }
}
