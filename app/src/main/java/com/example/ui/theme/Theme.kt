package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SkyboundColorScheme = darkColorScheme(
    primary = GoldMain,
    onPrimary = GoldOutline,
    primaryContainer = ButtonBlueBottom,
    onPrimaryContainer = TextWhite,
    secondary = CrystalCyan,
    onSecondary = SkyDeepBlue,
    secondaryContainer = PanelNavyLight,
    onSecondaryContainer = TextSkySoft,
    tertiary = GemPurple,
    onTertiary = TextWhite,
    background = SkyDeepBlue,
    onBackground = TextWhite,
    surface = PanelNavy,
    onSurface = TextWhite,
    surfaceVariant = PanelNavyLight,
    onSurfaceVariant = TextSkySoft,
    error = ButtonRedTop,
    onError = TextWhite,
    outline = PanelStroke
)

private val SkyboundShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SkyboundTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SkyboundColorScheme,
        typography = Typography,
        shapes = SkyboundShapes,
        content = content
    )
}
