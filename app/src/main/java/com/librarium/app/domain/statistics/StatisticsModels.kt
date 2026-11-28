package com.librarium.app.domain.statistics

import com.librarium.app.domain.model.Author
import com.librarium.app.domain.model.Collection
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingRecord
import com.librarium.app.domain.model.ReadingSession
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.Work
import java.time.YearMonth

data class MonthlyValue(
    val yearMonth: YearMonth,
    val value: Long,
)

data class AuthorStatistic(
    val authorId: String,
    val name: String,
    val completedWorks: Int,
)

data class FormatStatistic(
    val format: ReadingFormat,
    val completedRecords: Int,
)

data class GroupStatistic(
    val id: String,
    val title: String,
    val totalWorks: Int,
    val completedWorks: Int,
    val activeSeconds: Long,
)

data class LibraryStatistics(
    val totalWorks: Int = 0,
    val activeRecords: Int = 0,
    val completedRecords: Int = 0,
    val uniqueCompletedWorks: Int = 0,
    val completedThisMonth: Int = 0,
    val completedThisYear: Int = 0,
    val totalActiveSeconds: Long = 0,
    val averageActiveSecondsPerCompletedEbookRecord: Long? = null,
    val averageCalendarDays: Double? = null,
    val monthlyCompletions: List<MonthlyValue> = emptyList(),
    val monthlyActiveSeconds: List<MonthlyValue> = emptyList(),
    val authors: List<AuthorStatistic> = emptyList(),
    val formats: List<FormatStatistic> = emptyList(),
    val series: List<GroupStatistic> = emptyList(),
    val collections: List<GroupStatistic> = emptyList(),
)

data class WorkAuthorLink(val workId: String, val authorId: String)

data class SeriesWorkLink(val seriesId: String, val workId: String)

data class CollectionItemLink(val collectionId: String, val workId: String)

data class StatisticsInput(
    val works: List<Work> = emptyList(),
    val authors: List<Author> = emptyList(),
    val workAuthors: List<WorkAuthorLink> = emptyList(),
    val records: List<ReadingRecord> = emptyList(),
    val sessions: List<ReadingSession> = emptyList(),
    val series: List<Series> = emptyList(),
    val seriesWorks: List<SeriesWorkLink> = emptyList(),
    val collections: List<Collection> = emptyList(),
    val collectionItems: List<CollectionItemLink> = emptyList(),
)
