package com.librarium.app.feature.catalog

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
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
import com.librarium.app.design.component.EmptyState
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.theme.LocalLibrariumColors

@Composable
fun CatalogueScreen(
    onBack: () -> Unit,
    onImported: (String) -> Unit,
    onAddManually: () -> Unit,
    viewModel: CatalogueViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalLibrariumColors.current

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
                text = stringResource(R.string.catalog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink,
            )
        }

        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::updateQuery,
            placeholder = { Text(stringResource(R.string.catalog_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = viewModel::search, enabled = !state.loading) {
                Text(stringResource(R.string.catalog_search))
            }
            TextButton(onClick = onAddManually) {
                Text(stringResource(R.string.action_add_manually))
            }
        }

        if (state.loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (state.failedProviders.isNotEmpty()) {
            Text(
                text = stringResource(
                    if (state.results.isEmpty()) R.string.catalog_all_failed else R.string.catalog_partial_failure,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.warning,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }

        when {
            !state.searched -> EmptyState(
                title = stringResource(R.string.catalog_idle_title),
                message = stringResource(R.string.catalog_idle_message),
            )
            state.results.isEmpty() && !state.loading -> EmptyState(
                title = stringResource(R.string.catalog_no_results),
                message = stringResource(R.string.catalog_no_results_message),
                actionLabel = stringResource(R.string.action_add_manually),
                onAction = onAddManually,
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            ) {
                items(items = state.results, key = { it.provider.name + it.externalId }) { book ->
                    CatalogueRow(
                        book = book,
                        importing = state.importingKey == book.provider.name + ":" + book.externalId,
                        onImport = { viewModel.importBook(book, onImported) },
                    )
                }
                item {
                    MetaText(
                        text = stringResource(R.string.catalog_attribution),
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
        }
    }

    state.error?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            title = { Text(stringResource(R.string.catalog_error)) },
            text = { Text(domainErrorText(error)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissError) { Text(stringResource(R.string.action_ok)) }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}
