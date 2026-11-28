package com.librarium.app.feature.grouping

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
import com.librarium.app.core.ui.durationText
import com.librarium.app.design.component.ConfirmDialog
import com.librarium.app.design.component.CoverImage
import com.librarium.app.design.component.EmptyState
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.ProgressLine
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.DomainError
import com.librarium.app.feature.bookdetail.GroupPickerDialog

@Composable
fun GroupDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenWork: (String) -> Unit,
    viewModel: GroupDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalLibrariumColors.current
    var error by remember { mutableStateOf<DomainError?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<GroupCatalogueItemUi?>(null) }
    var editingComposition by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is GroupEvent.ShowError -> error = event.error
                is GroupEvent.OpenWork -> onOpenWork(event.workId)
            }
        }
    }

    if (state.loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.accent)
        }
        return
    }

    if (state.notFound) {
        EmptyState(
            title = stringResource(R.string.error_group_not_found),
            message = stringResource(R.string.group_no_members),
            actionLabel = stringResource(R.string.action_back),
            onAction = onBack,
        )
        return
    }

    val isSeries = state.kind == GroupKind.SERIES
    val hasCatalogueRecords = state.catalogueItems.any { !it.id.startsWith("local:") }
    val useCatalogue = isSeries && (state.hasExternalCatalogue || hasCatalogueRecords)
    val authorLine = state.catalogueItems.firstOrNull { it.authors.isNotBlank() }?.authors
        ?: state.members.firstOrNull { it.authors.isNotBlank() }?.authors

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
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.action_edit),
                    tint = colors.accent,
                )
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = colors.inkSecondary,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CoverImage(
                absolutePath = state.coverPath,
                title = state.title,
                modifier = Modifier.size(width = 92.dp, height = 138.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = state.title, style = MaterialTheme.typography.headlineSmall, color = colors.ink)
                Text(
                    text = stringResource(if (isSeries) R.string.series_title else R.string.collections_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkSecondary,
                )
                authorLine?.takeIf { it.isNotBlank() }?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                }
                state.description?.takeIf { it.isNotBlank() }?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                }
                ProgressLine(completed = state.completedWorks, total = state.totalWorks)
                if (isSeries) {
                    MetaText(stringResource(R.string.group_catalogue_total, state.totalWorks))
                    MetaText(stringResource(R.string.group_library_total, state.inLibraryWorks))
                }
                if (state.activeSeconds > 0) {
                    MetaText(
                        stringResource(R.string.group_total_time) + ": " + durationText(state.activeSeconds),
                    )
                }
            }
        }

        if (useCatalogue) {
            SeriesCatalogueSection(
                items = state.catalogueItems,
                syncStatus = state.syncStatus,
                lastSyncedAt = state.lastSyncedAt,
                hasExternalCatalogue = state.hasExternalCatalogue,
                editing = editingComposition,
                onToggleEditing = { editingComposition = !editingComposition },
                onRefresh = viewModel::refreshCatalogue,
                onOpenWork = onOpenWork,
                onSelectItem = { selectedItem = it },
                onMoveItem = viewModel::moveCatalogueItem,
                onRemoveItem = viewModel::removeCatalogueItem,
                onAddWork = { showPicker = true },
            )
        } else {
            GroupMembersSection(
                state = state,
                onOpenWork = onOpenWork,
                onAddWork = { showPicker = true },
                onMarkCompleted = viewModel::markCompleted,
                onMove = viewModel::move,
                onRemove = viewModel::removeWork,
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showPicker) {
        GroupPickerDialog(
            title = stringResource(R.string.work_picker_title),
            options = state.availableWorks,
            emptyMessage = stringResource(R.string.work_picker_empty),
            onDismiss = { showPicker = false },
            onPick = { workId ->
                if (useCatalogue) viewModel.addCatalogueWork(workId) else viewModel.addWork(workId)
                showPicker = false
            },
        )
    }

    selectedItem?.let { item ->
        CatalogueItemDialog(
            item = item,
            onDismiss = { selectedItem = null },
            onAdd = {
                viewModel.addCatalogueItem(item.id)
                selectedItem = null
            },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(if (isSeries) R.string.series_delete_title else R.string.collection_delete_title),
            message = stringResource(if (isSeries) R.string.series_delete_message else R.string.collection_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                confirmDelete = false
                viewModel.deleteGroup(onBack)
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }

    error?.let { domainError ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text(stringResource(R.string.error_generic)) },
            text = { Text(domainErrorText(domainError)) },
            confirmButton = {
                TextButton(onClick = { error = null }) { Text(stringResource(R.string.action_ok)) }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

