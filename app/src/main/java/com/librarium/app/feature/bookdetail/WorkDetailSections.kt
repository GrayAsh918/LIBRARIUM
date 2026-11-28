package com.librarium.app.feature.bookdetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.core.common.Formatters
import com.librarium.app.core.ui.durationText
import com.librarium.app.core.ui.formatText
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.component.StatusChip
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.ReadingRecordWithSessions
import com.librarium.app.domain.model.WorkDetails

@Composable
internal fun HistorySection(
    details: WorkDetails,
    onOpenRecord: (String) -> Unit,
    onDeleteRecord: (String) -> Unit,
) {
    SectionHeader(title = stringResource(R.string.work_history_section))
    if (details.records.isEmpty()) {
        Text(
            text = stringResource(R.string.work_no_history),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalLibrariumColors.current.inkSecondary,
        )
        return
    }
    details.records.forEach { item ->
        RecordRow(
            item = item,
            onClick = { onOpenRecord(item.record.id) },
            onDelete = { onDeleteRecord(item.record.id) },
        )
    }
}

@Composable
private fun RecordRow(
    item: ReadingRecordWithSessions,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalLibrariumColors.current
    val record = item.record
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusChip(status = record.status)
                Text(
                    text = formatText(record.format),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkSecondary,
                )
            }
            Spacer(Modifier.height(4.dp))
            Formatters.localDate(record.startedLocalDate)?.let {
                MetaText(stringResource(R.string.label_started_on, it))
            }
            Formatters.localDate(record.completedLocalDate)?.let {
                MetaText(stringResource(R.string.label_completed_on, it))
            }
            val summary = buildList {
                if (item.activeSeconds > 0) add(durationText(item.activeSeconds))
                if (item.sessions.isNotEmpty()) add(item.sessions.size.toString())
            }.joinToString(" · ")
            if (summary.isNotBlank()) MetaText(summary)
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.action_delete),
                tint = colors.inkSecondary,
            )
        }
    }
}

@Composable
internal fun WorkStatsSection(details: WorkDetails) {
    val colors = LocalLibrariumColors.current
    val latestCompleted = details.records
        .map { it.record }
        .filter { it.status == com.librarium.app.domain.model.ReadingStatus.COMPLETED }
        .maxByOrNull { it.updatedAt }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.work_active_time),
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary,
        )
        Text(
            text = durationText(details.activeTimeSeconds),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink,
        )
        Text(
            text = stringResource(R.string.work_calendar_span),
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = if (latestCompleted == null) {
                stringResource(R.string.value_not_available)
            } else {
                com.librarium.app.core.ui.calendarDaysText(
                    latestCompleted.startedLocalDate,
                    latestCompleted.completedLocalDate,
                )
            },
            style = MaterialTheme.typography.titleLarge,
            color = colors.ink,
        )
    }
}

@Composable
internal fun WorkMetaSection(details: WorkDetails, workTypeLabel: String) {
    val colors = LocalLibrariumColors.current
    val work = details.work
    val rows = buildList {
        work.publicationYear?.let { add(stringResource(R.string.field_year) to it.toString()) }
        work.pageCount?.let { add(stringResource(R.string.field_pages) to it.toString()) }
        work.languageCode?.let { add(stringResource(R.string.field_language) to it) }
        add(stringResource(R.string.field_type) to workTypeLabel)
        Formatters.instantDate(work.createdAt, java.time.ZoneId.systemDefault())?.let {
            add(stringResource(R.string.label_added) to it)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (label, value) ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = label, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                Text(text = value, style = MaterialTheme.typography.bodySmall, color = colors.ink)
            }
        }
    }
}
