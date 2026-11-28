package com.librarium.app.feature.reading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.librarium.app.R
import com.librarium.app.core.common.Formatters
import com.librarium.app.core.ui.calendarDaysText
import com.librarium.app.core.ui.durationText
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.theme.LocalLibrariumColors

internal fun formatElapsed(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, secs)
}

@Composable
internal fun TimerCard(
    hasOpenTimer: Boolean,
    elapsedSeconds: Long,
    needsConfirmation: Boolean,
    canStart: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onDiscard: () -> Unit,
) {
    val colors = LocalLibrariumColors.current
    Surface(color = colors.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (hasOpenTimer) {
                    stringResource(R.string.reading_timer_running)
                } else {
                    stringResource(R.string.reading_timer_start)
                },
                style = MaterialTheme.typography.labelLarge,
                color = colors.inkSecondary,
            )
            Text(
                text = formatElapsed(elapsedSeconds),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Light,
                    fontSize = 40.sp,
                ),
                color = colors.ink,
            )
            if (needsConfirmation) {
                Text(
                    text = stringResource(R.string.reading_timer_confirm_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.danger,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasOpenTimer) {
                    Button(onClick = onStop) { Text(stringResource(R.string.reading_timer_stop)) }
                    TextButton(onClick = onDiscard) { Text(stringResource(R.string.reading_timer_discard)) }
                } else {
                    Button(onClick = onStart, enabled = canStart) {
                        Text(stringResource(R.string.reading_timer_start))
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReadingStatsBlock(
    activeSeconds: Long,
    startedIso: String?,
    completedIso: String?,
) {
    val colors = LocalLibrariumColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.reading_active_time),
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary,
        )
        Text(text = durationText(activeSeconds), style = MaterialTheme.typography.headlineSmall, color = colors.ink)
        Text(
            text = stringResource(R.string.reading_calendar_span),
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = calendarDaysText(startedIso, completedIso),
            style = MaterialTheme.typography.titleLarge,
            color = colors.ink,
        )
        Formatters.localDate(startedIso)?.let { MetaText(stringResource(R.string.label_started_on, it)) }
        Formatters.localDate(completedIso)?.let { MetaText(stringResource(R.string.label_completed_on, it)) }
    }
}
