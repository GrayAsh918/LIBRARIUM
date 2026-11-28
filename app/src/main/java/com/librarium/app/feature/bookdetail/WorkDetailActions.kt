package com.librarium.app.feature.bookdetail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.core.ui.readingActionLabelKey
import com.librarium.app.design.component.ChipButton
import com.librarium.app.design.component.statusLabel
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.WorkDetails

@Composable
internal fun FormatSelector(
    selected: ReadingFormat,
    onSelect: (ReadingFormat) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ReadingFormat.entries.forEach { format ->
            ChipButton(
                label = stringResource(
                    if (format == ReadingFormat.EBOOK) R.string.format_ebook else R.string.format_audio,
                ),
                selected = selected == format,
                onClick = { onSelect(format) },
            )
        }
    }
}

@Composable
internal fun WorkActions(
    details: WorkDetails,
    selectedFormat: ReadingFormat,
    hasOpenTimer: Boolean,
    onStart: () -> Unit,
    onPlanned: () -> Unit,
    onFormatChange: (ReadingFormat) -> Unit,
    onOpenRecord: (String) -> Unit,
    onOpenTimer: (String) -> Unit,
    onStatusChange: (String, ReadingStatus) -> Unit,
) {
    val active = details.activeRecord
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (active == null) {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(readingActionLabelKey(details.latestRecord?.status, selectedFormat)))
            }
            OutlinedButton(onClick = onPlanned, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reading_add_planned))
            }
            FormatSelector(selected = selectedFormat, onSelect = onFormatChange)
        } else {
            Button(onClick = { onOpenRecord(active.id) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reading_open_record))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (active.status == ReadingStatus.IN_PROGRESS) {
                    TextButton(onClick = { onStatusChange(active.id, ReadingStatus.PAUSED) }) {
                        Text(stringResource(R.string.reading_pause))
                    }
                }
                TextButton(onClick = { onStatusChange(active.id, ReadingStatus.COMPLETED) }) {
                    Text(stringResource(R.string.reading_complete))
                }
                TextButton(onClick = { onStatusChange(active.id, ReadingStatus.ABANDONED) }) {
                    Text(stringResource(R.string.reading_abandon))
                }
            }
            if (active.format == ReadingFormat.EBOOK) {
                TextButton(onClick = { onOpenTimer(active.id) }) {
                    Text(
                        stringResource(
                            if (hasOpenTimer) R.string.home_timer_open else R.string.reading_timer_start,
                        ),
                    )
                }
            }
            Text(
                text = statusLabel(active.status),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}
