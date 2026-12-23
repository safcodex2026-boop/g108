package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorErrorSoft = androidx.compose.ui.graphics.Color(0xFFFFB4B4)

private val Card108ColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = EmeraldDeep,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldBright,
    secondary = EmeraldElevated,
    onSecondary = IvoryText,
    secondaryContainer = EmeraldSurface,
    onSecondaryContainer = IvoryText,
    tertiary = SuccessGreen,
    onTertiary = EmeraldDeep,
    background = EmeraldDeep,
    onBackground = IvoryText,
    surface = EmeraldFelt,
    onSurface = IvoryText,
    surfaceVariant = EmeraldCard,
    onSurfaceVariant = IvorySubtext,
    outline = EmeraldBorder,
    outlineVariant = EmeraldSurface,
    error = DangerRed,
    onError = IvoryText,
    errorContainer = DangerContainer,
    onErrorContainer = ColorErrorSoft,
)

val Card108Shapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun Card108Theme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = Card108ColorScheme,
        typography = Card108Typography,
        shapes = Card108Shapes,
        content = content,
    )
}
