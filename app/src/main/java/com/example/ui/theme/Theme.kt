package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ScamShieldDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = NavyMidnight,
    primaryContainer = NavyElevated,
    onPrimaryContainer = CrispWhite,
    secondary = SafeGreen,
    onSecondary = NavyMidnight,
    secondaryContainer = SafeGreenContainer,
    onSecondaryContainer = SafeGreenText,
    tertiary = SuspiciousYellow,
    onTertiary = NavyMidnight,
    tertiaryContainer = SuspiciousYellowContainer,
    onTertiaryContainer = SuspiciousYellowText,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedContainer,
    onErrorContainer = DangerRedText,
    background = NavyMidnight,
    onBackground = CrispWhite,
    surface = NavyDeep,
    onSurface = CrispWhite,
    surfaceVariant = NavySurface,
    onSurfaceVariant = NeutralSlate,
    outline = NavyBorder,
    outlineVariant = NavyElevated
)

private val ScamShieldLightColorScheme = lightColorScheme(
    primary = CyberBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = LightNavyText,
    secondary = SafeGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = SuspiciousYellow,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF92400E),
    error = DangerRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = LightBackground,
    onBackground = LightNavyText,
    surface = LightSurface,
    onSurface = LightNavyText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMutedText,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

val ScamShieldShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ScamShieldTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ScamShieldDarkColorScheme else ScamShieldLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ScamShieldTypography,
        shapes = ScamShieldShapes,
        content = content
    )
}
