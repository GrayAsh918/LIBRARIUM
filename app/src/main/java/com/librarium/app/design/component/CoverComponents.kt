package com.librarium.app.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.librarium.app.R
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.Cover

/** Neutral designed placeholder for missing covers; never a broken image icon. */
@Composable
fun CoverPlaceholder(
    title: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = LocalLibrariumColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(if (compact) 18.dp else 28.dp)) {
            val stroke = Stroke(width = size.minDimension * 0.07f, cap = StrokeCap.Round)
            val color = colors.inkSecondary.copy(alpha = 0.55f)
            val left = size.width * 0.12f
            val top = size.height * 0.18f
            val width = size.width * 0.76f
            val height = size.height * 0.64f
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(width, height),
                cornerRadius = CornerRadius(size.width * 0.06f),
                style = stroke,
            )
            drawLine(
                color = color,
                start = Offset(size.width / 2f, top),
                end = Offset(size.width / 2f, top + height),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
        }
        if (!compact && title.isNotBlank()) {
            Text(
                text = title,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Shows a locally stored cover file. [absolutePath] is resolved by the caller from the
 * app-owned cover store; a missing file always falls back to the designed placeholder.
 */
@Composable
fun CoverImage(
    absolutePath: String?,
    title: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (absolutePath == null) {
        CoverPlaceholder(title = title, modifier = modifier, compact = compact)
    } else {
        AsyncImage(
            model = java.io.File(absolutePath),
            contentDescription = stringResource(R.string.a11y_cover_of, title),
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(8.dp)),
        )
    }
}

@Composable
fun CoverLoadingBox(modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(LocalLibrariumColors.current.surfaceVariant))
}
