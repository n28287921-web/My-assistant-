package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = DeepSpaceNavy,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = CyanGlow,
    secondary = NeonTeal,
    onSecondary = DeepSpaceNavy,
    secondaryContainer = CyberSlateElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = DeepCobalt,
    onTertiary = Color.White,
    background = DeepSpaceNavy,
    onBackground = TextPrimary,
    surface = MidnightBlueSurface,
    onSurface = TextPrimary,
    surfaceVariant = CyberSlateCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = MidnightBlueSurface,
    surfaceContainer = CyberSlateCard,
    surfaceContainerHigh = CyberSlateElevated,
    outline = CyberBorder,
    outlineVariant = Color(0xFF152B52),
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = Color(0xFF421220),
    onErrorContainer = Color(0xFFFFD9DF)
)

val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JarvisVipTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
