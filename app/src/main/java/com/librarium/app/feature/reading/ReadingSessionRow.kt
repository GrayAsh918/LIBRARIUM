package com.librarium.app.feature.reading

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.ReadingSession
import com.librarium.app.domain.model.SessionEntryMode

@Composable
internal fun SessionRow(
    session: ReadingSession,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalLibrariumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = Formatters.localDate(session.sessionDate) ?: session.sessionDate,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
            )
            MetaText(
                stringResource(
                    if (session.entryMode == SessionEntryMode.TIMER) {
                        R.string.reading_session_timer
                    } else {
                        R.string.reading_session_manual
                    },
                ),
            )
        }
        Text(
            text = durationText(session.durationSeconds),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.ink,
        )
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.action_delete),
                tint = colors.inkSecondary,
            )
        }
    }
}
