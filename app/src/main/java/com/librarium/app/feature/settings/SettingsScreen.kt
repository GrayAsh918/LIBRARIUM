package com.librarium.app.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librarium.app.BuildConfig
import com.librarium.app.R
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.backup.BackupPreview
import com.librarium.app.domain.backup.ImportMode
import com.librarium.app.domain.model.DomainError
import java.time.LocalDate

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalLibrariumColors.current
    val resources = LocalResources.current

    var preview by remember { mutableStateOf<BackupPreview?>(null) }
    var pendingUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<DomainError?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> uri?.let(viewModel::export) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            viewModel.inspect(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.Exported -> message = resources.getString(R.string.backup_export_success)
                is SettingsEvent.PreviewReady -> preview = event.preview
                is SettingsEvent.Imported -> {
                    message = resources.getString(R.string.backup_import_success, event.summary.worksImported)
                    preview = null
                    pendingUri = null
                }
                is SettingsEvent.ShowError -> error = event.error
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.ink,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.settings_library_section))
            MetaText(stringResource(R.string.settings_counts, state.works, state.completedRecords))
            MetaText(stringResource(R.string.settings_offline_note))
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(title = stringResource(R.string.settings_data_section))
            SettingRow(
                title = stringResource(R.string.settings_export),
                subtitle = stringResource(R.string.settings_backup_hint),
                enabled = !state.busy,
                onClick = { exportLauncher.launch("librarium-backup-${LocalDate.now()}.zip") },
            )
            SettingRow(
                title = stringResource(R.string.settings_import),
                subtitle = stringResource(R.string.backup_import_title),
                enabled = !state.busy,
                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
            )
            if (state.busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            message?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.success)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.settings_about_section))
            MetaText(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME))
            MetaText(stringResource(R.string.catalog_attribution))
            MetaText(stringResource(R.string.settings_offline_note))
        }
        Spacer(Modifier.height(16.dp))
    }

    preview?.let { previewData ->
        BackupPreviewDialog(
            preview = previewData,
            onMerge = {
                val uri = pendingUri
                preview = null
                if (uri != null) viewModel.restore(uri, ImportMode.MERGE)
            },
            onReplaceRequested = { confirmReplace = true },
            onDismiss = { preview = null },
        )
    }

    if (confirmReplace) {
        ReplaceBackupDialog(
            onConfirm = {
                confirmReplace = false
                preview = null
                val uri = pendingUri
                if (uri != null) viewModel.restore(uri, ImportMode.REPLACE)
            },
            onDismiss = { confirmReplace = false },
        )
    }

    error?.let { domainError ->
        SettingsErrorDialog(error = domainError, onDismiss = { error = null })
    }
}
