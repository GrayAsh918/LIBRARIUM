package com.librarium.app.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.design.component.EmptyState

@Composable
internal fun LibraryBody(
    state: LibraryUiState,
    onOpenWork: (String) -> Unit,
    onOpenSeries: (String) -> Unit,
    onOpenCollection: (String) -> Unit,
    onAddWork: () -> Unit,
    onOpenCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    when (state.tab) {
        LibraryTab.WORKS -> {
            when {
                !state.hasAnyWorks -> EmptyState(
                    title = stringResource(R.string.library_empty_title),
                    message = stringResource(R.string.library_empty_message),
                    actionLabel = stringResource(R.string.action_add_book),
                    onAction = onAddWork,
                    modifier = modifier,
                )
                state.works.isEmpty() -> EmptyState(
                    title = stringResource(R.string.library_empty_filtered),
                    message = stringResource(R.string.library_empty_filtered_message),
                    modifier = modifier,
                )
                state.viewMode == LibraryViewMode.GRID -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    modifier = modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(items = state.works, key = { it.work.id }) { summary ->
                        WorkGridItem(summary = summary, onClick = { onOpenWork(summary.work.id) })
                    }
                }
                else -> LazyColumn(
                    modifier = modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                ) {
                    items(items = state.works, key = { it.work.id }) { summary ->
                        WorkRowItem(summary = summary, onClick = { onOpenWork(summary.work.id) })
                    }
                }
            }
        }
        LibraryTab.SERIES, LibraryTab.COLLECTIONS -> {
            val isSeries = state.tab == LibraryTab.SERIES
            val groups = state.groups.filter { it.isSeries == isSeries }
            if (groups.isEmpty()) {
                EmptyState(
                    title = stringResource(if (isSeries) R.string.series_empty_title else R.string.collections_empty_title),
                    message = stringResource(if (isSeries) R.string.series_empty_message else R.string.collections_empty_message),
                    modifier = modifier,
                )
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                ) {
                    items(items = groups, key = { it.id }) { card ->
                        GroupRow(
                            card = card,
                            onClick = {
                                if (isSeries) onOpenSeries(card.id) else onOpenCollection(card.id)
                            },
                        )
                    }
                }
            }
        }
    }
}
