package com.librarium.app.feature.grouping

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.design.component.CoverImage
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SeriesSyncStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun SeriesCatalogueSection(
    items: List<GroupCatalogueItemUi>,
    syncStatus: SeriesSyncStatus,
    lastSyncedAt: Long?,
    hasExternalCatalogue: Boolean,
    editing: Boolean,
    onToggleEditing: () -> Unit,
    onRefresh: () -> Unit,
    onOpenWork: (String) -> Unit,
    onSelectItem: (GroupCatalogueItemUi) -> Unit,
    onMoveItem: (String, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onAddWork: () -> Unit,
) {
    val colors = LocalLibrariumColors.current
    SectionHeader(
        title = stringResource(R.string.group_members),
        actionLabel = if (hasExternalCatalogue) stringResource(R.string.group_refresh_composition) else null,
        onAction = if (hasExternalCatalogue) onRefresh else null,
    )
    if (hasExternalCatalogue) {
        MetaText(syncLabel(syncStatus))
        if (syncStatus == SeriesSyncStatus.FAILED) {
            Text(
                text = stringResource(R.string.group_sync_failed),
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger,
            )
        }
        lastSyncedAt?.let { MetaText(stringResource(R.string.group_last_sync, formatDate(it))) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onToggleEditing) {
                Text(stringResource(if (editing) R.string.action_done else R.string.group_edit_composition))
            }
            if (editing) {
                TextButton(onClick = onAddWork) {
                    Text(stringResource(R.string.group_add_work))
                }
            }
        }
    }
    if (items.isEmpty()) {
        MetaText(
            if (syncStatus == SeriesSyncStatus.LOADING) {
                stringResource(R.string.group_sync_loading)
            } else {
                stringResource(R.string.group_no_members)
            },
        )
        return
    }
    items.forEachIndexed { index, item ->
        SeriesCatalogueRow(
            item = item,
            editing = editing,
            canMoveUp = index > 0,
            canMoveDown = index < items.lastIndex,
            onClick = {
                if (!editing) {
                    if (item.workId != null) onOpenWork(item.workId) else onSelectItem(item)
                }
            },
            onMoveUp = { onMoveItem(item.id, -1) },
            onMoveDown = { onMoveItem(item.id, 1) },
            onRemove = { onRemoveItem(item.id) },
        )
    }
}

@Composable
private fun SeriesCatalogueRow(
    item: GroupCatalogueItemUi,
    editing: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalLibrariumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.positionLabel ?: "",
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary,
            modifier = Modifier.size(width = 26.dp, height = 20.dp),
        )
        CoverImage(
            absolutePath = item.coverPath,
            title = item.title,
            modifier = Modifier.size(width = 48.dp, height = 70.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            item.originalTitle?.takeIf { it.isNotBlank() }?.let { MetaText(it) }
            if (item.authors.isNotBlank()) MetaText(item.authors)
            val details = buildList {
                item.year?.let { add(it.toString()) }
                add(catalogueStatusText(item))
            }
            Text(
                text = details.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = statusColor(item),
            )
        }
        if (editing) {
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.action_move_up),
                    tint = if (canMoveUp) colors.inkSecondary else colors.divider,
                )
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.action_move_down),
                    tint = if (canMoveDown) colors.inkSecondary else colors.divider,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.action_remove),
                    tint = colors.inkSecondary,
                )
            }
        }
    }
}

@Composable
private fun syncLabel(status: SeriesSyncStatus): String = stringResource(
    when (status) {
        SeriesSyncStatus.NOT_LOADED -> R.string.group_sync_not_loaded
        SeriesSyncStatus.LOADING -> R.string.group_sync_loading
        SeriesSyncStatus.COMPLETE -> R.string.group_sync_complete
        SeriesSyncStatus.PARTIAL -> R.string.group_sync_partial
        SeriesSyncStatus.FAILED -> R.string.group_sync_failed
    },
)

@Composable
private fun catalogueStatusText(item: GroupCatalogueItemUi): String {
    if (!item.inLibrary) return stringResource(R.string.group_status_not_in_library)
    return when (item.readingStatus) {
        ReadingStatus.IN_PROGRESS -> if (item.readingFormat == com.librarium.app.domain.model.ReadingFormat.AUDIO) {
            stringResource(R.string.group_status_listening)
        } else {
            stringResource(R.string.group_status_reading)
        }
        ReadingStatus.PAUSED -> stringResource(R.string.group_status_paused)
        ReadingStatus.COMPLETED -> stringResource(R.string.group_status_completed)
        ReadingStatus.ABANDONED -> stringResource(R.string.group_status_abandoned)
        ReadingStatus.PLANNED -> stringResource(R.string.status_planned)
        null -> stringResource(R.string.group_status_in_library)
    }
}

@Composable
private fun statusColor(item: GroupCatalogueItemUi) = when {
    item.completed -> LocalLibrariumColors.current.success
    item.inLibrary -> LocalLibrariumColors.current.accent
    else -> LocalLibrariumColors.current.inkSecondary
}

@Composable
internal fun CatalogueItemDialog(
    item: GroupCatalogueItemUi,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item.originalTitle?.takeIf { it.isNotBlank() }?.let { MetaText(it) }
                if (item.authors.isNotBlank()) MetaText(item.authors)
                item.year?.let { MetaText(it.toString()) }
                MetaText(catalogueStatusText(item))
                item.positionLabel?.let { MetaText(stringResource(R.string.group_members) + " " + it) }
            }
        },
        confirmButton = {
            if (!item.inLibrary) {
                androidx.compose.material3.TextButton(onClick = onAdd) {
                    Text(stringResource(R.string.group_add_catalogue_item))
                }
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

private fun formatDate(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ISO_LOCAL_DATE)

