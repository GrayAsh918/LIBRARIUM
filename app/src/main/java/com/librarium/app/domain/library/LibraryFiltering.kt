package com.librarium.app.domain.library

import com.librarium.app.domain.model.LibraryFilterState
import com.librarium.app.domain.model.LibrarySort
import com.librarium.app.domain.model.WorkSummary
import java.text.Collator
import java.util.Locale

/** Local search, status filter and locale-aware sorting for the library list. */
object LibraryFiltering {

    fun apply(
        items: List<WorkSummary>,
        filter: LibraryFilterState,
        locale: Locale = Locale.getDefault(),
    ): List<WorkSummary> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
        val query = filter.query.trim()

        val filtered = items.filter { item ->
            val statusMatches = filter.status == null ||
                item.latestStatus == filter.status ||
                (filter.status == com.librarium.app.domain.model.ReadingStatus.IN_PROGRESS &&
                    item.activeRecord?.status == com.librarium.app.domain.model.ReadingStatus.IN_PROGRESS)
            val queryMatches = query.isEmpty() || matches(item, query)
            statusMatches && queryMatches
        }

        return when (filter.sort) {
            LibrarySort.TITLE -> filtered.sortedWith { a, b -> collator.compare(a.work.title, b.work.title) }
            LibrarySort.AUTHOR -> filtered.sortedWith { a, b ->
                val authors = collator.compare(a.authorNames, b.authorNames)
                if (authors != 0) authors else collator.compare(a.work.title, b.work.title)
            }
            LibrarySort.DATE_ADDED -> filtered.sortedByDescending { it.work.createdAt }
            LibrarySort.START_DATE -> filtered.sortedByDescending { it.activeRecord?.startedAtEpochMs ?: 0L }
            LibrarySort.COMPLETION_DATE -> filtered.sortedByDescending {
                it.activeRecord?.completedAtEpochMs ?: it.lastActivityAt
            }
            LibrarySort.LAST_ACTIVITY -> filtered.sortedByDescending { it.lastActivityAt }
        }
    }

    private fun matches(item: WorkSummary, query: String): Boolean {
        val haystack = buildString {
            append(item.work.title).append(' ')
            append(item.work.subtitle.orEmpty()).append(' ')
            append(item.authorNames).append(' ')
            append(item.seriesNames.joinToString(" ")).append(' ')
            append(item.collectionNames.joinToString(" "))
        }.lowercase(Locale.getDefault())
        return haystack.contains(query.lowercase(Locale.getDefault()))
    }
}
