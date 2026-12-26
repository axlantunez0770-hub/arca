package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ArcanaColorScheme = darkColorScheme(
    primary = AntiqueGold,
    onPrimary = ObsidianNight,
    primaryContainer = Color(0xFF3A2D15),
    onPrimaryContainer = AntiqueGoldBright,
    secondary = ArcaneCrimson,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF471220),
    onSecondaryContainer = Color(0xFFFFD8DF),
    tertiary = ArcaneShield,
    onTertiary = ObsidianNight,
    background = ObsidianNight,
    onBackground = ParchmentText,
    surface = ObsidianSurface,
    onSurface = ParchmentText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = MutedAsh,
    outline = ObsidianCardBorder,
    outlineVariant = Color(0xFF282036),
    error = Color(0xFFFF5E6C),
    onError = Color(0xFF2E040A)
)

private val ArcanaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun ArcanaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArcanaColorScheme,
        typography = Typography,
        shapes = ArcanaShapes,
        content = content
    )
}
