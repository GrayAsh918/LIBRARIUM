package com.librarium.app.feature.bookedit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librarium.app.R
import com.librarium.app.core.ui.domainErrorText
import com.librarium.app.core.ui.workTypeText
import com.librarium.app.design.component.CoverImage
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.WorkType
import java.io.File

@Composable
fun WorkEditScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: WorkEditViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalLibrariumColors.current
    val context = LocalContext.current
    var error by remember { mutableStateOf<DomainError?>(null) }
    var typeMenu by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importCover(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                WorkEditEvent.Saved -> onSaved()
                is WorkEditEvent.ShowError -> error = event.error
            }
        }
    }

    val coverPath = state.newCover?.let { draft ->
        File(context.filesDir, draft.relativePath).takeIf { it.exists() }?.absolutePath
    } ?: state.existingCoverPath

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.ink,
                )
            }
            Text(
                text = stringResource(if (state.isNew) R.string.work_new_title else R.string.work_edit_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::save, enabled = !state.saving) {
                Text(stringResource(R.string.action_save))
            }
        }

        if (state.loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CoverImage(
                    absolutePath = coverPath,
                    title = state.title,
                    modifier = Modifier.size(width = 96.dp, height = 144.dp),
                )
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                ) {
                    Text(
                        stringResource(
                            if (coverPath == null) R.string.action_choose_cover else R.string.action_change_cover,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                label = { Text(stringResource(R.string.field_title)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.subtitle,
                onValueChange = viewModel::setSubtitle,
                label = { Text(stringResource(R.string.field_subtitle)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.authors,
                onValueChange = viewModel::setAuthors,
                label = { Text(stringResource(R.string.field_authors)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.description,
                onValueChange = viewModel::setDescription,
                label = { Text(stringResource(R.string.field_description)) },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth(),

            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = state.year,
                    onValueChange = viewModel::setYear,
                    label = { Text(stringResource(R.string.field_year)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = state.pages,
                    onValueChange = viewModel::setPages,
                    label = { Text(stringResource(R.string.field_pages)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = state.language,
                onValueChange = viewModel::setLanguage,
                label = { Text(stringResource(R.string.field_language)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Box {
                OutlinedTextField(
                    value = workTypeText(state.workType),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.field_type)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { typeMenu = true },
                )
                DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                    WorkType.entries.forEach { type ->
                        DropdownMenuItem(
                            text = { Text(workTypeText(type)) },
                            onClick = {
                                viewModel.setWorkType(type)
                                typeMenu = false
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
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
