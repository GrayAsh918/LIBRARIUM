package com.librarium.app.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.theme.LocalLibrariumColors
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun Header(state: HomeUiState, onAddWork: () -> Unit) {
    val colors = LocalLibrariumColors.current
    val greeting = when (state.greeting) {
        Greeting.MORNING -> stringResource(R.string.home_greeting_morning)
        Greeting.DAY -> stringResource(R.string.home_greeting_day)
        Greeting.EVENING -> stringResource(R.string.home_greeting_evening)
    }
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = greeting, style = MaterialTheme.typography.headlineMedium, color = colors.ink)
            Text(
                text = state.today.format(
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.getDefault()),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
            )
            if (state.totalWorks > 0) {
                Text(
                    text = stringResource(R.string.home_completed_this_month, state.completedThisMonth),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        IconButton(onClick = onAddWork) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.action_add_book),
                tint = colors.accent,
            )
        }
    }
}
