package com.librarium.app.feature.bookdetail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librarium.app.R
import com.librarium.app.core.ui.domainErrorText
import com.librarium.app.core.ui.rememberCoverPath
import com.librarium.app.design.component.ConfirmDialog
import com.librarium.app.design.component.CoverImage
import com.librarium.app.design.component.DatePickerModal
import com.librarium.app.design.component.EmptyState
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.StatusChip
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.ReadingStatus
import java.time.LocalDate

enum class PickerKind { SERIES, COLLECTIONS }

@Composable
fun WorkDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenReading: (String) -> Unit,
    onOpenSeries: (String) -> Unit,
    onOpenCollection: (String) -> Unit,
    viewModel: WorkDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var error by remember { mutableStateOf<DomainError?>(null) }
    var confirmDeleteWork by remember { mutableStateOf(false) }
    var recordToDelete by remember { mutableStateOf<String?>(null) }
    var dateTarget by remember { mutableStateOf<Pair<String, ReadingStatus>?>(null) }
    var picker by remember { mutableStateOf<PickerKind?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is WorkDetailEvent.OpenReading -> onOpenReading(event.recordId)
                is WorkDetailEvent.ShowError -> error = event.error
                WorkDetailEvent.WorkDeleted -> onBack()
            }
        }
    }

    val colors = LocalLibrariumColors.current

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

    val details = state.details
    if (details == null) {
        EmptyState(
            title = stringResource(R.string.work_not_found),
            message = stringResource(R.string.work_no_history),
            actionLabel = stringResource(R.string.action_back),
            onAction = onBack,
        )
        return
    }

    val coverPath = rememberCoverPath(details.cover)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.ink,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.action_edit),
                    tint = colors.accent,
                )
            }
            IconButton(onClick = { confirmDeleteWork = true }) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = colors.inkSecondary,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CoverImage(
                absolutePath = coverPath,
                title = details.work.title,
                modifier = Modifier.size(width = 104.dp, height = 156.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = details.work.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink,
                )
                details.work.subtitle?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                }
                MetaText(
                    details.authors.joinToString(", ") { it.displayName }
                        .ifBlank { stringResource(R.string.label_unknown_author) },
                )
                details.latestRecord?.let { record -> StatusChip(status = record.status) }
                details.seriesMemberships.firstOrNull()?.let { membership -> MetaText(membership.series.name) }
                details.collectionMemberships.firstOrNull()?.let { membership ->
                    MetaText(membership.collection.title)
                }
            }
        }

        WorkActions(
            details = details,
            selectedFormat = state.selectedFormat,
            hasOpenTimer = state.openTimer != null,
            onStart = viewModel::startReading,
            onPlanned = viewModel::addToPlanned,
            onFormatChange = viewModel::selectFormat,
            onOpenRecord = onOpenReading,
            onOpenTimer = onOpenReading,
            onStatusChange = { recordId, status ->
                if (status == ReadingStatus.PAUSED) {
                    viewModel.changeStatus(recordId, status, LocalDate.now())
                } else {
                    dateTarget = recordId to status
                }
            },
        )

        WorkStatsSection(details)

        HistorySection(
            details = details,
            onOpenRecord = onOpenReading,
            onDeleteRecord = { recordToDelete = it },
        )

        MembershipSection(
            details = details,
            onOpenSeries = onOpenSeries,
            onOpenCollection = onOpenCollection,
            onAddToSeries = { picker = PickerKind.SERIES },
            onAddToCollection = { picker = PickerKind.COLLECTIONS },
        )

        details.work.description?.let { description ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.field_description),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(text = description, style = MaterialTheme.typography.bodyMedium, color = colors.ink)
            }
        }

        WorkMetaSection(
            details = details,
            workTypeLabel = com.librarium.app.core.ui.workTypeText(details.work.workType),
        )
        Spacer(Modifier.height(16.dp))
    }

    dateTarget?.let { (recordId, status) ->
        val initialDate = LocalDate.now()
        com.librarium.app.design.component.DatePickerModal(
            initialDate = initialDate,
            title = if (status == ReadingStatus.COMPLETED) {
                stringResource(R.string.reading_completion_date)
            } else {
                stringResource(R.string.reading_abandon)
            },
            onDismiss = { dateTarget = null },
            onDateSelected = { date ->
                viewModel.changeStatus(recordId, status, date)
                dateTarget = null
            },
        )
    }

    if (confirmDeleteWork) {
        ConfirmDialog(
            title = stringResource(R.string.work_delete_title),
            message = stringResource(R.string.work_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                confirmDeleteWork = false
                viewModel.deleteWork()
            },
            onDismiss = { confirmDeleteWork = false },
            destructive = true,
        )
    }

    recordToDelete?.let { recordId ->
        ConfirmDialog(
            title = stringResource(R.string.reading_delete_record_title),
            message = stringResource(R.string.reading_delete_record_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.deleteRecord(recordId)
                recordToDelete = null
            },
            onDismiss = { recordToDelete = null },
            destructive = true,
        )
    }

    picker?.let { kind ->
        val isSeries = kind == PickerKind.SERIES
        val options = if (isSeries) {
            state.series
                .filter { series -> details.seriesMemberships.none { it.series.id == series.id } }
                .map { it.id to it.name }
        } else {
            state.collections
                .filter { collection -> details.collectionMemberships.none { it.collection.id == collection.id } }
                .map { it.id to it.title }
        }
        com.librarium.app.feature.bookdetail.GroupPickerDialog(
            title = stringResource(R.string.action_add),
            options = options,
            emptyMessage = stringResource(
                if (isSeries) R.string.series_empty_message else R.string.collections_empty_message,
            ),
            onDismiss = { picker = null },
            onPick = { id ->
                if (isSeries) viewModel.addToSeries(id, null) else viewModel.addToCollection(id)
                picker = null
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
