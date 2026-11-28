package com.librarium.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librarium.app.R
import com.librarium.app.core.ui.durationText
import com.librarium.app.design.component.EmptyState
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.component.StatTile

@Composable
fun HomeScreen(
    onOpenReading: (String) -> Unit = {},
    onOpenWork: (String) -> Unit = {},
    onAddWork: () -> Unit = {},
    onOpenCatalog: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        onOpenReading = onOpenReading,
        onOpenWork = onOpenWork,
        onAddWork = onAddWork,
        onOpenCatalog = onOpenCatalog,
    )
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onOpenReading: (String) -> Unit,
    onOpenWork: (String) -> Unit,
    onAddWork: () -> Unit,
    onOpenCatalog: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Header(state = state, onAddWork = onAddWork)

        state.openTimer?.let { timer ->
            TimerBanner(timer = timer, onClick = { onOpenReading(timer.record.id) })
        }

        if (state.reading.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = stringResource(R.string.home_now_reading))
                ActiveRow(items = state.reading, onOpenReading = onOpenReading)
            }
        }

        if (state.listening.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = stringResource(R.string.home_now_listening))
                ActiveRow(items = state.listening, onOpenReading = onOpenReading)
            }
        }

        if (state.totalWorks == 0) {
            EmptyState(
                title = stringResource(R.string.home_empty_title),
                message = stringResource(R.string.home_empty_message),
                actionLabel = stringResource(R.string.action_add_book),
                onAction = onAddWork,
            )
            androidx.compose.material3.TextButton(onClick = onOpenCatalog) {
                androidx.compose.material3.Text(stringResource(R.string.action_find_online))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = stringResource(R.string.home_month_summary))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        value = state.completedThisMonth.toString(),
                        label = stringResource(R.string.stat_completed_records),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        value = durationText(state.activeSecondsThisMonth),
                        label = stringResource(R.string.stat_total_time),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (state.recentCompleted.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(title = stringResource(R.string.home_recently_completed))
                    state.recentCompleted.forEach { summary ->
                        CompletedRow(summary = summary, onClick = { onOpenWork(summary.work.id) })
                    }
                }
            }
        }
    }
}
