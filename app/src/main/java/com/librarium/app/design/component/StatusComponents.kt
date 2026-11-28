package com.librarium.app.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.ReadingStatus

@Composable
fun StatusChip(status: ReadingStatus, modifier: Modifier = Modifier) {
    val colors = LocalLibrariumColors.current
    val color = statusColor(status)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(text = statusLabel(status), style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
fun statusLabel(status: ReadingStatus): String = when (status) {
    ReadingStatus.PLANNED -> stringResource(R.string.status_planned)
    ReadingStatus.IN_PROGRESS -> stringResource(R.string.status_in_progress)
    ReadingStatus.PAUSED -> stringResource(R.string.status_paused)
    ReadingStatus.COMPLETED -> stringResource(R.string.status_completed)
    ReadingStatus.ABANDONED -> stringResource(R.string.status_abandoned)
}

@Composable
fun StatusDot(status: ReadingStatus, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(RoundedCornerShape(50))
            .background(statusColor(status)),
    )
}

@Composable
fun statusColor(status: ReadingStatus): androidx.compose.ui.graphics.Color {
    val colors = LocalLibrariumColors.current
    return when (status) {
        ReadingStatus.COMPLETED -> colors.success
        ReadingStatus.IN_PROGRESS -> colors.accent
        ReadingStatus.PAUSED -> colors.warning
        ReadingStatus.ABANDONED -> colors.danger
        ReadingStatus.PLANNED -> colors.inkSecondary
    }
}
