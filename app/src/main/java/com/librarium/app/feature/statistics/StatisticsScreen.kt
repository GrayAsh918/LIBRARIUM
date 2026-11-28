package com.librarium.app.feature.statistics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librarium.app.R
import com.librarium.app.core.common.Formatters
import com.librarium.app.core.ui.durationText
import com.librarium.app.design.component.EmptyState
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.component.StatTile
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.statistics.LibraryStatistics

@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val statistics by viewModel.statistics.collectAsStateWithLifecycle()
    val colors = LocalLibrariumColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = stringResource(R.string.statistics_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.ink,
        )

        if (statistics.totalWorks == 0) {
            EmptyState(
                title = stringResource(R.string.stat_empty_title),
                message = stringResource(R.string.stat_empty_message),
            )
            return@Column
        }

        MetricsGrid(statistics)
        MonthlyChart(
            title = stringResource(R.string.stat_monthly_completions),
            values = statistics.monthlyCompletions.map { it.value.toFloat() },
            labels = statistics.monthlyCompletions.map { Formatters.monthLabel(it.yearMonth) },
            summary = statistics.monthlyCompletions.sumOf { it.value }.toString(),
        )
        MonthlyChart(
            title = stringResource(R.string.stat_monthly_time),
            values = statistics.monthlyActiveSeconds.map { it.value.toFloat() },
            labels = statistics.monthlyActiveSeconds.map { Formatters.monthLabel(it.yearMonth) },
            summary = durationText(statistics.monthlyActiveSeconds.sumOf { it.value }),
        )

        AuthorsSection(statistics)
        FormatsSection(statistics)
        GroupsSection(statistics)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MetricsGrid(statistics: LibraryStatistics) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                value = statistics.uniqueCompletedWorks.toString(),
                label = stringResource(R.string.stat_unique_completed),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                value = statistics.completedRecords.toString(),
                label = stringResource(R.string.stat_completed_records),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                value = statistics.completedThisMonth.toString(),
                label = stringResource(R.string.stat_this_month),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                value = statistics.completedThisYear.toString(),
                label = stringResource(R.string.stat_this_year),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                value = durationText(statistics.totalActiveSeconds),
                label = stringResource(R.string.stat_total_time),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                value = statistics.averageActiveSecondsPerCompletedEbookRecord
                    ?.let { durationText(it) }
                    ?: stringResource(R.string.value_not_available),
                label = stringResource(R.string.stat_avg_time),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                value = statistics.averageCalendarDays
                    ?.let { String.format(java.util.Locale.getDefault(), "%.1f", it) }
                    ?: stringResource(R.string.value_not_available),
                label = stringResource(R.string.stat_avg_days),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                value = statistics.totalWorks.toString(),
                label = stringResource(R.string.stat_total_works),
                modifier = Modifier.weight(1f),
            )
        }
        MetaText(stringResource(R.string.stat_unique_hint))
    }
}
