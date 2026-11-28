package com.librarium.app.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.core.ui.durationText
import com.librarium.app.core.ui.rememberCoverPath
import com.librarium.app.core.ui.statusText
import com.librarium.app.design.component.CoverImage
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.ProgressLine
import com.librarium.app.design.component.StatusChip
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.WorkSummary

@Composable
internal fun WorkGridItem(summary: WorkSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalLibrariumColors.current
    val coverPath = rememberCoverPath(summary.cover)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        CoverImage(
            absolutePath = coverPath,
            title = summary.work.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            compact = true,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = summary.work.title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = summary.authorNames.ifBlank { stringResource(R.string.label_unknown_author) },
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        summary.latestStatus?.let { status ->
            Spacer(Modifier.height(2.dp))
            Text(
                text = statusText(status, summary.latestFormat),
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent,
            )
        }
    }
}

@Composable
internal fun WorkRowItem(summary: WorkSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalLibrariumColors.current
    val coverPath = rememberCoverPath(summary.cover)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverImage(
            absolutePath = coverPath,
            title = summary.work.title,
            modifier = Modifier.size(width = 46.dp, height = 69.dp),
            compact = true,
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = summary.work.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                summary.latestStatus?.let { StatusChip(status = it) }
            }
            MetaText(summary.authorNames.ifBlank { stringResource(R.string.label_unknown_author) })
            val details = buildList {
                summary.seriesNames.firstOrNull()?.let { add(it) }
                summary.collectionNames.firstOrNull()?.let { add(it) }
                if (summary.activeTimeSeconds > 0) add(durationText(summary.activeTimeSeconds))
            }
            if (details.isNotEmpty()) {
                MetaText(details.joinToString(" · "))
            }
        }
    }
}


@Composable
internal fun GroupRow(card: GroupCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalLibrariumColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverImage(
            absolutePath = null,
            title = card.title,
            modifier = Modifier.size(width = 52.dp, height = 78.dp),
            compact = true,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            ProgressLine(completed = card.completedWorks, total = card.totalWorks)
            if (card.activeSeconds > 0) {
                MetaText(durationText(card.activeSeconds))
            }
        }
    }
}
