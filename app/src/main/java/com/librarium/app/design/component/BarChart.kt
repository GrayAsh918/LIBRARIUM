package com.librarium.app.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.librarium.app.design.theme.LocalLibrariumColors

/**
 * Minimal bar chart drawn with Canvas. Values are rendered as bars only; numeric labels
 * and units are regular text supplied by the caller, which keeps the chart accessible.
 */
@Composable
fun BarChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
    barColor: Color = LocalLibrariumColors.current.accent,
    description: String? = null,
) {
    val colors = LocalLibrariumColors.current
    val semanticsModifier = if (description != null) {
        Modifier.semantics { contentDescription = description }
    } else {
        Modifier
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(semanticsModifier),
    ) {
        if (values.isEmpty()) return@Canvas
        val max = values.max().coerceAtLeast(1f)
        val gap = size.width / (values.size * 4f)
        val barWidth = (size.width - gap * (values.size + 1)) / values.size
        values.forEachIndexed { index, value ->
            val barHeight = (value / max) * (size.height - 2f)
            val left = gap + index * (barWidth + gap)
            drawRoundRect(
                color = if (value <= 0f) colors.divider else barColor,
                topLeft = Offset(left, size.height - barHeight.coerceAtLeast(1f)),
                size = Size(barWidth, barHeight.coerceAtLeast(1f)),
                cornerRadius = CornerRadius(barWidth / 4f),
            )
        }
    }
}
