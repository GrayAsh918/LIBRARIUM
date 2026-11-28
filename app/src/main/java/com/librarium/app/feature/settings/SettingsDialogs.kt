package com.librarium.app.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.core.ui.domainErrorText
import com.librarium.app.design.component.ConfirmDialog
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.backup.BackupPreview
import com.librarium.app.domain.backup.ImportMode
import com.librarium.app.domain.model.DomainError

@Composable
internal fun SettingRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLibrariumColors.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
    }
}

@Composable
internal fun BackupPreviewDialog(
    preview: BackupPreview,
    onMerge: () -> Unit,
    onReplaceRequested: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_import_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(
                        R.string.backup_preview_message,
                        preview.works,
                        preview.readingRecords,
                        preview.covers,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                val created = com.librarium.app.core.common.Formatters.instantDate(
                    preview.createdAtEpochMs,
                    java.time.ZoneId.systemDefault(),
                )
                if (created != null) {
                    MetaText(stringResource(R.string.backup_created_at, created))
                }
                MetaText(stringResource(R.string.backup_version, preview.formatVersion))
            }
        },
        confirmButton = {
            TextButton(onClick = onMerge) { Text(stringResource(R.string.backup_import_merge)) }
        },
        dismissButton = {
            TextButton(onClick = onReplaceRequested) {
                Text(stringResource(R.string.backup_import_replace))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
internal fun ReplaceBackupDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.backup_import_replace),
        message = stringResource(R.string.backup_replace_warning),
        confirmLabel = stringResource(R.string.action_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}

@Composable
internal fun SettingsErrorDialog(error: DomainError, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.error_generic)) },
        text = { Text(domainErrorText(error)) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Suppress("unused")
private val importModeReference = ImportMode.MERGE
