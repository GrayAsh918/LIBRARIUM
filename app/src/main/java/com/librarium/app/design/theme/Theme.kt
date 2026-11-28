package com.librarium.app.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val LibrariumColorScheme = lightColorScheme(
    primary = Accent,
    onPrimary = Surface,
    primaryContainer = AccentSoft,
    onPrimaryContainer = Ink,
    secondary = InkSecondary,
    onSecondary = Surface,
    secondaryContainer = SurfaceVariant,
    onSecondaryContainer = Ink,
    tertiary = Success,
    onTertiary = Surface,
    background = Canvas,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = Divider,
    outlineVariant = Divider,
    error = Danger,
    onError = Surface,
)

private val LibrariumShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** Extra semantic tokens that are not part of the Material color scheme. */
data class LibrariumColors(
    val canvas: androidx.compose.ui.graphics.Color = Canvas,
    val surface: androidx.compose.ui.graphics.Color = Surface,
    val surfaceVariant: androidx.compose.ui.graphics.Color = SurfaceVariant,
    val ink: androidx.compose.ui.graphics.Color = Ink,
    val inkSecondary: androidx.compose.ui.graphics.Color = InkSecondary,
    val accent: androidx.compose.ui.graphics.Color = Accent,
    val accentSoft: androidx.compose.ui.graphics.Color = AccentSoft,
    val success: androidx.compose.ui.graphics.Color = Success,
    val warning: androidx.compose.ui.graphics.Color = Warning,
    val danger: androidx.compose.ui.graphics.Color = Danger,
    val divider: androidx.compose.ui.graphics.Color = Divider,
)

val LocalLibrariumColors = staticCompositionLocalOf { LibrariumColors() }

@Composable
fun LibrariumTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLibrariumColors provides LibrariumColors()) {
        MaterialTheme(
            colorScheme = LibrariumColorScheme,
            typography = LibrariumTypography,
            shapes = LibrariumShapes,
            content = content,
        )
    }
}
