package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.UiAccentPreset

private val SkylemShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SkylemTheme(
    accentPreset: UiAccentPreset = UiAccentPreset.SKY,
    content: @Composable () -> Unit,
) {
    val primaryColor = Color(accentPreset.primaryHex)
    val deepColor = Color(accentPreset.deepHex)
    val softContainer = primaryColor.copy(alpha = 0.14f)

    val colorScheme = lightColorScheme(
        primary = primaryColor,
        onPrimary = InkOnAccent,
        primaryContainer = softContainer,
        onPrimaryContainer = deepColor,
        secondary = SkyCyan,
        onSecondary = InkOnAccent,
        secondaryContainer = SkyPrimaryWash,
        onSecondaryContainer = InkPrimary,
        tertiary = StatusPurple,
        onTertiary = InkOnAccent,
        tertiaryContainer = StatusPurpleSoft,
        onTertiaryContainer = StatusPurple,
        background = SkyCanvas,
        onBackground = InkPrimary,
        surface = SkySurfaceRaised,
        onSurface = InkPrimary,
        surfaceVariant = SkySurfaceInset,
        onSurfaceVariant = InkSecondary,
        outline = NeuBorderSoft,
        outlineVariant = NeuShadowDarkSoft,
        error = StatusDanger,
        onError = InkOnAccent,
        errorContainer = StatusDangerSoft,
        onErrorContainer = StatusDanger,
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SkylemTypography,
        shapes = SkylemShapes,
        content = content,
    )
}
