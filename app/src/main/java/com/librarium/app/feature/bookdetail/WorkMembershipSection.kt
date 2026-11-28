package com.librarium.app.feature.bookdetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.WorkDetails

@Composable
internal fun MembershipSection(
    details: WorkDetails,
    onOpenSeries: (String) -> Unit,
    onOpenCollection: (String) -> Unit,
    onAddToSeries: () -> Unit,
    onAddToCollection: () -> Unit,
) {
    val colors = LocalLibrariumColors.current
    SectionHeader(
        title = stringResource(R.string.work_series_section),
        actionLabel = stringResource(R.string.action_add),
        onAction = onAddToSeries,
    )
    if (details.seriesMemberships.isEmpty()) {
        MetaText(stringResource(R.string.series_empty_message))
    } else {
        details.seriesMemberships.forEach { membership ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSeries(membership.series.id) }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = membership.series.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val label = membership.positionLabel
                    ?: membership.position?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }
                if (label != null) MetaText(label)
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    SectionHeader(
        title = stringResource(R.string.work_collections_section),
        actionLabel = stringResource(R.string.action_add),
        onAction = onAddToCollection,
    )
    if (details.collectionMemberships.isEmpty()) {
        MetaText(stringResource(R.string.collections_empty_message))
    } else {
        details.collectionMemberships.forEach { membership ->
            Text(
                text = membership.collection.title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenCollection(membership.collection.id) }
                    .padding(vertical = 6.dp),
            )
        }
    }
}

@Composable
internal fun GroupPickerDialog(
    title: String,
    options: List<Pair<String, String>>,
    emptyMessage: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (options.isEmpty()) {
                    Text(emptyMessage, style = MaterialTheme.typography.bodyMedium)
                } else {
                    options.forEach { (id, label) ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = LocalLibrariumColors.current.ink,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(id) }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
