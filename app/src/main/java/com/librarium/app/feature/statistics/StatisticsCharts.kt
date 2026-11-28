package com.librarium.app.feature.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.core.ui.durationText
import com.librarium.app.design.component.BarChart
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.ProgressLine
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.statistics.LibraryStatistics

@Composable
internal fun MonthlyChart(
    title: String,
    values: List<Float>,
    labels: List<String>,
    summary: String,
) {
    val colors = LocalLibrariumColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader(title = title)
        Text(text = summary, style = MaterialTheme.typography.titleLarge, color = colors.ink)
        BarChart(values = values, description = title, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetaText(labels.firstOrNull().orEmpty())
            MetaText(labels.lastOrNull().orEmpty())
        }
    }
}

@Composable
internal fun AuthorsSection(statistics: LibraryStatistics) {
    if (statistics.authors.isEmpty()) return
    val colors = LocalLibrariumColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader(title = stringResource(R.string.stat_top_authors))
        statistics.authors.forEach { author ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = author.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.stat_books_value, author.completedWorks),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
        }
    }
}

@Composable
internal fun FormatsSection(statistics: LibraryStatistics) {
    val colors = LocalLibrariumColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader(title = stringResource(R.string.stat_formats))
        statistics.formats.forEach { format ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = stringResource(
                        if (format.format == ReadingFormat.EBOOK) R.string.format_ebook else R.string.format_audio,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.ink,
                )
                Text(
                    text = format.completedRecords.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                )
            }
        }
    }
}

@Composable
internal fun GroupsSection(statistics: LibraryStatistics) {
    val colors = LocalLibrariumColors.current
    val groups = statistics.series + statistics.collections
    if (groups.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = stringResource(R.string.stat_groups))
        groups.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = group.title, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
                ProgressLine(completed = group.completedWorks, total = group.totalWorks)
                if (group.activeSeconds > 0) MetaText(durationText(group.activeSeconds))
            }
        }
    }
}
