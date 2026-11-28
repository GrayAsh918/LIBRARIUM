package com.librarium.app.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.catalogue.ProviderSearchState
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.ExternalProvider

@Composable
fun providerLabel(provider: ExternalProvider): String = stringResource(
    when (provider) {
        ExternalProvider.OPEN_LIBRARY -> R.string.provider_open_library
        ExternalProvider.GOOGLE_BOOKS -> R.string.provider_google_books
        ExternalProvider.WIKIDATA -> R.string.provider_wikidata
        ExternalProvider.FANTLAB -> R.string.provider_fantlab
        ExternalProvider.OTHER -> R.string.catalog_source_generic
    },
)

@Composable
fun ProviderStatusRow(state: ProviderSearchState, modifier: Modifier = Modifier) {
    val colors = LocalLibrariumColors.current
    val label = providerLabel(state.provider)
    val text = when (state.status) {
        SearchProviderStatus.LOADING -> stringResource(R.string.search_provider_loading, label)
        SearchProviderStatus.SUCCESS -> stringResource(R.string.search_provider_found, label, state.resultCount)
        SearchProviderStatus.EMPTY -> stringResource(R.string.search_provider_empty, label)
        SearchProviderStatus.RATE_LIMITED -> stringResource(R.string.search_provider_rate_limited, label)
        SearchProviderStatus.UNAVAILABLE -> stringResource(R.string.search_provider_unavailable, label)
        SearchProviderStatus.TIMEOUT -> stringResource(R.string.search_provider_timeout, label)
    }
    val color = when (state.status) {
        SearchProviderStatus.SUCCESS -> colors.success
        SearchProviderStatus.EMPTY -> colors.inkSecondary
        SearchProviderStatus.LOADING -> colors.inkSecondary
        SearchProviderStatus.RATE_LIMITED -> colors.warning
        SearchProviderStatus.UNAVAILABLE, SearchProviderStatus.TIMEOUT -> colors.danger
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
        if (state.fromCache && state.status != SearchProviderStatus.LOADING) {
            Text(
                text = stringResource(R.string.search_cached_note),
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary,
            )
        }
    }
}

@Composable
fun ProviderStatusColumn(
    providers: List<ProviderSearchState>,
    modifier: Modifier = Modifier,
) {
    if (providers.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        providers.forEach { provider -> ProviderStatusRow(provider) }
    }
}
