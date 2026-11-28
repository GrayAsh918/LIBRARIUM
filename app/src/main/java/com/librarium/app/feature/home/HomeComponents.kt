package com.librarium.app.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.core.common.Formatters
import com.librarium.app.core.ui.durationText
import com.librarium.app.core.ui.rememberCoverPath
import com.librarium.app.core.ui.statusText
import com.librarium.app.design.component.CoverImage
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.ActiveReadingItem
import com.librarium.app.domain.model.WorkSummary

@Composable
internal fun ActiveRow(items: List<ActiveReadingItem>, onOpenReading: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items.forEach { item ->
            ActiveCard(item = item, onClick = { onOpenReading(item.record.id) })
        }
    }
}

@Composable
private fun ActiveCard(item: ActiveReadingItem, onClick: () -> Unit) {
    val colors = LocalLibrariumColors.current
    val coverPath = rememberCoverPath(item.cover)
    Row(
        modifier = Modifier
            .width(268.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverImage(
            absolutePath = coverPath,
            title = item.work.title,
            modifier = Modifier.size(width = 62.dp, height = 93.dp),
            compact = true,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.work.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.authorNames.isNotBlank()) {
                MetaText(item.authorNames)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = statusText(item.record.status, item.record.format),
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent,
            )
            MetaText(durationText(item.activeTimeSeconds))
        }
    }
}

@Composable
internal fun CompletedRow(summary: WorkSummary, onClick: () -> Unit) {
    val colors = LocalLibrariumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(50)),
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(6.dp)) {
                drawCircle(color = colors.success)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = summary.work.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MetaText(summary.authorNames.ifBlank { stringResource(R.string.label_unknown_author) })
        }
        val completedDate = summary.activeRecord?.completedLocalDate
        if (completedDate != null) {
            Formatters.localDate(completedDate)?.let { MetaText(it) }
        }
    }
}
