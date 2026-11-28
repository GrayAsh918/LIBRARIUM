package com.librarium.app.feature.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librarium.app.R
import com.librarium.app.design.component.ChipButton
import com.librarium.app.design.component.statusLabel
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.LibrarySort
import com.librarium.app.domain.model.ReadingStatus

@Composable
fun LibraryScreen(
    onOpenWork: (String) -> Unit = {},
    onOpenSeries: (String) -> Unit = {},
    onOpenCollection: (String) -> Unit = {},
    onAddWork: () -> Unit = {},
    onAddSeries: () -> Unit = {},
    onAddCollection: () -> Unit = {},
    onOpenCatalog: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalLibrariumColors.current

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.nav_library),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::toggleViewMode) {
                    Text(
                        text = stringResource(
                            if (state.viewMode == LibraryViewMode.GRID) R.string.view_list else R.string.view_grid,
                        ),
                    )
                }
                IconButton(onClick = onOpenCatalog) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.action_find_online),
                        tint = colors.accent,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
            ) {
                ChipButton(
                    label = stringResource(R.string.tab_works),
                    selected = state.tab == LibraryTab.WORKS,
                    onClick = { viewModel.selectTab(LibraryTab.WORKS) },
                )
                ChipButton(
                    label = stringResource(R.string.tab_series),
                    selected = state.tab == LibraryTab.SERIES,
                    onClick = { viewModel.selectTab(LibraryTab.SERIES) },
                )
                ChipButton(
                    label = stringResource(R.string.tab_collections),
                    selected = state.tab == LibraryTab.COLLECTIONS,
                    onClick = { viewModel.selectTab(LibraryTab.COLLECTIONS) },
                )
            }

            if (state.tab == LibraryTab.WORKS) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::updateQuery,
                    placeholder = { Text(stringResource(R.string.search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChipButton(
                        label = stringResource(R.string.filter_all),
                        selected = state.status == null,
                        onClick = { viewModel.updateStatus(null) },
                    )
                    ReadingStatus.entries.forEach { status ->
                        ChipButton(
                            label = statusLabel(status),
                            selected = state.status == status,
                            onClick = { viewModel.updateStatus(status) },
                        )
                    }
                    SortButton(sort = state.sort, onSortChange = viewModel::updateSort)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            if (state.tab == LibraryTab.SERIES) onAddSeries() else onAddCollection()
                        },
                    ) {
                        Text(stringResource(R.string.action_add))
                    }
                }
            }



            LibraryBody(
                state = state,
                onOpenWork = onOpenWork,
                onOpenSeries = onOpenSeries,
                onOpenCollection = onOpenCollection,
                onAddWork = onAddWork,
                onOpenCatalog = onOpenCatalog,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }

        ExtendedFloatingActionButton(
            onClick = {
                when (state.tab) {
                    LibraryTab.WORKS -> onAddWork()
                    LibraryTab.SERIES -> onAddSeries()
                    LibraryTab.COLLECTIONS -> onAddCollection()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            containerColor = colors.accent,
            contentColor = colors.surface,
            text = { Text(stringResource(R.string.action_add)) },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
        )
    }
}

@Composable
private fun SortButton(sort: LibrarySort, onSortChange: (LibrarySort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text(sortLabel(sort)) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            LibrarySort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(sortLabel(option)) },
                    onClick = {
                        onSortChange(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun sortLabel(sort: LibrarySort): String = stringResource(
    when (sort) {
        LibrarySort.TITLE -> R.string.sort_title
        LibrarySort.AUTHOR -> R.string.sort_author
        LibrarySort.DATE_ADDED -> R.string.sort_date_added
        LibrarySort.START_DATE -> R.string.sort_start_date
        LibrarySort.COMPLETION_DATE -> R.string.sort_completion_date
        LibrarySort.LAST_ACTIVITY -> R.string.sort_last_activity
    },
)
