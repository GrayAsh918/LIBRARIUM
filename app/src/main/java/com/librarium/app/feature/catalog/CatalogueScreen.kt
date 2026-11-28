package com.librarium.app.feature.catalog

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librarium.app.R
import com.librarium.app.core.ui.domainErrorText
import com.librarium.app.design.component.EmptyState
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.catalogue.SearchProviderStatus

@Composable
fun CatalogueScreen(
    onBack: () -> Unit,
    onImported: (String) -> Unit,
    onAddManually: () -> Unit,
    viewModel: CatalogueViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalLibrariumColors.current
    val keyboard = LocalSoftwareKeyboardController.current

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
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = viewModel::clearQuery) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.search_clear),
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    viewModel.submitSearch()
                    keyboard?.hide()
                },
            ),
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
            Button(
                onClick = {
                    viewModel.submitSearch()
                    keyboard?.hide()
                },
                enabled = state.query.isNotBlank() && !state.loading,
            ) {
                Text(stringResource(R.string.catalog_search))
            }
            TextButton(onClick = onAddManually) {
                Text(stringResource(R.string.action_add_manually))
            }
        }

        if (state.loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (state.searched) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ProviderStatusColumn(providers = state.providers)
                if (state.offline) {
                    MetaText(stringResource(R.string.search_offline_note))
                } else {
                    if (state.fromCache) {
                        MetaText(stringResource(R.string.search_cached_note))
                    }
                    val hasFailure = state.providers.any {
                        it.status == SearchProviderStatus.UNAVAILABLE ||
                            it.status == SearchProviderStatus.TIMEOUT ||
                            it.status == SearchProviderStatus.RATE_LIMITED
                    }
                    if (hasFailure && state.results.isNotEmpty()) {
                        MetaText(stringResource(R.string.search_partial_note))
                    }
                }
            }
        }

        when {
            !state.searched -> Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyState(
                    title = stringResource(R.string.catalog_idle_title),
                    message = stringResource(R.string.catalog_idle_message),
                    actionLabel = stringResource(R.string.action_add_manually),
                    onAction = onAddManually,
                )
                MetaText(
                    text = stringResource(R.string.search_manual_note),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            state.results.isNotEmpty() -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            ) {
                items(items = state.results, key = { it.stableKey }) { book ->
                    CatalogueRow(
                        book = book,
                        importing = state.importingKey == book.stableKey,
                        onImport = { viewModel.importBook(book, onImported) },
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.hasMore) {
                            OutlinedButton(
                                onClick = viewModel::loadMore,
                                enabled = !state.loadingMore && !state.loading,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (state.loadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(stringResource(R.string.search_load_more))
                                }
                            }
                        }
                        TextButton(onClick = viewModel::submitSearch, enabled = !state.loading) {
                            Text(stringResource(R.string.search_retry))
                        }
                        MetaText(text = stringResource(R.string.catalog_attribution))
                    }
                }
            }
            state.loading -> Spacer(Modifier.weight(1f))
            state.allProvidersUnavailable -> EmptyState(
                title = stringResource(R.string.catalog_error),
                message = stringResource(R.string.catalog_all_failed),
                actionLabel = stringResource(R.string.search_retry),
                onAction = viewModel::submitSearch,
                modifier = Modifier.weight(1f),
            )
            else -> Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyState(
                    title = stringResource(R.string.catalog_no_results),
                    message = stringResource(R.string.catalog_no_results_message),
                    actionLabel = stringResource(R.string.action_add_manually),
                    onAction = onAddManually,
                )
                TextButton(onClick = viewModel::submitSearch, enabled = !state.loading) {
                    Text(stringResource(R.string.search_retry))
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
