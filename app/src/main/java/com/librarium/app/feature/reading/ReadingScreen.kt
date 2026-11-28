package com.librarium.app.feature.reading

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librarium.app.R
import com.librarium.app.core.ui.formatText
import com.librarium.app.design.component.DatePickerModal
import com.librarium.app.design.component.EmptyState
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.MinutesInputDialog
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.component.StatusChip
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingSession
import com.librarium.app.domain.model.ReadingStatus
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun ReadingScreen(
    onBack: () -> Unit,
    viewModel: ReadingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalLibrariumColors.current

    var error by remember { mutableStateOf<DomainError?>(null) }
    var dateAction by remember { mutableStateOf<ReadingStatus?>(null) }
    var sessionDateToAdd by remember { mutableStateOf<LocalDate?>(null) }
    var showAddDatePicker by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<ReadingSession?>(null) }
    var timerConfirmCandidate by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ReadingEvent.ShowError -> error = event.error
                is ReadingEvent.ConfirmTimer -> timerConfirmCandidate = event.candidateSeconds
                is ReadingEvent.TimerStopped -> Unit
            }
        }
    }

    LaunchedEffect(state.hasOpenTimer) {
        while (state.hasOpenTimer) {
            viewModel.tick()
            delay(1_000)
        }
    }

    if (state.loading) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = colors.accent)
        }
        return
    }

    val recordWithSessions = state.record
    if (recordWithSessions == null) {
        EmptyState(
            title = stringResource(R.string.error_record_not_found),
            message = stringResource(R.string.work_no_history),
            actionLabel = stringResource(R.string.action_back),
            onAction = onBack,
        )
        return
    }

    val record = recordWithSessions.record
    val isEbook = record.format == ReadingFormat.EBOOK

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.ink,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = { viewModel.deleteRecord(onBack) }) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = colors.inkSecondary,
                )
            }
        }

        Text(
            text = state.work?.work?.title ?: stringResource(R.string.reading_record_title),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink,
        )
        MetaText(
            state.work?.authors?.joinToString(", ") { it.displayName }
                ?: stringResource(R.string.label_unknown_author),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusChip(status = record.status)
            Text(
                text = formatText(record.format),
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSecondary,
            )
        }

        if (isEbook) {
            TimerCard(
                hasOpenTimer = state.hasOpenTimer,
                elapsedSeconds = state.elapsedSeconds,
                needsConfirmation = state.timerNeedsConfirmation,
                canStart = record.status == ReadingStatus.IN_PROGRESS,
                onStart = viewModel::startTimer,
                onStop = viewModel::stopTimer,
                onDiscard = viewModel::discardTimer,
            )
        } else {
            Text(
                text = stringResource(R.string.reading_audiobook_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
            )
        }


        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (record.status == ReadingStatus.IN_PROGRESS) {
                TextButton(onClick = { viewModel.changeStatus(ReadingStatus.PAUSED, LocalDate.now()) }) {
                    Text(stringResource(R.string.reading_pause))
                }
            }
            if (record.status == ReadingStatus.PAUSED) {
                TextButton(onClick = { viewModel.changeStatus(ReadingStatus.IN_PROGRESS, LocalDate.now()) }) {
                    Text(stringResource(R.string.reading_resume))
                }
            }
            if (record.status == ReadingStatus.PLANNED) {
                TextButton(onClick = { viewModel.changeStatus(ReadingStatus.IN_PROGRESS, LocalDate.now()) }) {
                    Text(
                        stringResource(
                            if (record.format == ReadingFormat.AUDIO) {
                                R.string.reading_start_audio
                            } else {
                                R.string.reading_start_ebook
                            },
                        ),
                    )
                }
            }
            if (record.status != ReadingStatus.COMPLETED) {
                TextButton(onClick = { dateAction = ReadingStatus.COMPLETED }) {
                    Text(stringResource(R.string.reading_complete))
                }
            }
            if (record.status != ReadingStatus.ABANDONED && record.status != ReadingStatus.COMPLETED) {
                TextButton(onClick = { dateAction = ReadingStatus.ABANDONED }) {
                    Text(stringResource(R.string.reading_abandon))
                }
            }
        }

        ReadingStatsBlock(
            activeSeconds = recordWithSessions.activeSeconds,
            startedIso = record.startedLocalDate,
            completedIso = record.completedLocalDate,
        )

        if (isEbook) {
            SectionHeader(
                title = stringResource(R.string.reading_sessions),
                actionLabel = stringResource(R.string.reading_manual_add),
                onAction = { showAddDatePicker = true },
            )
            if (recordWithSessions.sessions.isEmpty()) {
                MetaText(stringResource(R.string.reading_no_sessions))
            } else {
                recordWithSessions.sessions.forEach { session ->
                    SessionRow(
                        session = session,
                        onClick = { editingSession = session },
                        onDelete = { viewModel.deleteSession(session.id) },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    dateAction?.let { status ->
        DatePickerModal(
            initialDate = LocalDate.now(),
            title = if (status == ReadingStatus.COMPLETED) {
                stringResource(R.string.reading_completion_date)
            } else {
                stringResource(R.string.reading_start_date)
            },
            onDismiss = { dateAction = null },
            onDateSelected = { date ->
                viewModel.changeStatus(status, date)
                dateAction = null
            },
        )
    }

    if (showAddDatePicker) {
        DatePickerModal(
            initialDate = LocalDate.now(),
            title = stringResource(R.string.reading_manual_date),
            onDismiss = { showAddDatePicker = false },
            onDateSelected = { date ->
                showAddDatePicker = false
                sessionDateToAdd = date
            },
        )
    }

    sessionDateToAdd?.let { date ->
        MinutesInputDialog(
            title = stringResource(R.string.reading_manual_add),
            initialMinutes = "30",
            errorText = null,
            onDismiss = { sessionDateToAdd = null },
            onConfirm = { minutes ->
                viewModel.addManualSession(date, minutes)
                sessionDateToAdd = null
            },
        )
    }

    editingSession?.let { session ->
        MinutesInputDialog(
            title = stringResource(R.string.reading_manual_add),
            initialMinutes = (session.durationSeconds / 60).coerceAtLeast(1).toString(),
            errorText = null,
            onDismiss = { editingSession = null },
            onConfirm = { minutes ->
                viewModel.updateSession(
                    sessionId = session.id,
                    date = LocalDate.parse(session.sessionDate),
                    minutesText = minutes,
                )
                editingSession = null
            },
        )
    }

    timerConfirmCandidate?.let { candidate ->
        MinutesInputDialog(
            title = stringResource(R.string.reading_timer_confirm_title),
            initialMinutes = (candidate / 60).coerceAtLeast(1).toString(),
            errorText = null,
            onDismiss = { timerConfirmCandidate = null },
            onConfirm = { minutes ->
                viewModel.confirmTimer(minutes)
                timerConfirmCandidate = null
            },
        )
    }

    error?.let { domainError ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text(stringResource(R.string.error_generic)) },
            text = { Text(com.librarium.app.core.ui.domainErrorText(domainError)) },
            confirmButton = {
                TextButton(onClick = { error = null }) { Text(stringResource(R.string.action_ok)) }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}
