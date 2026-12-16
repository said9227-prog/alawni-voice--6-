package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AlawniDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = NavyDeep,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldGlow,
    secondary = SkyBlueAccent,
    onSecondary = NavyDeep,
    secondaryContainer = SkyBlueContainer,
    onSecondaryContainer = PureWhite,
    tertiary = EmeraldGlow,
    background = NavyDeep,
    onBackground = PureWhite,
    surface = NavySurface,
    onSurface = PureWhite,
    surfaceVariant = NavyCard,
    onSurfaceVariant = SlateMuted,
    outline = NavyBorder,
    error = ErrorCoral,
    onError = PureWhite,
    errorContainer = ErrorContainerDark
)

private val AlawniLightColorScheme = lightColorScheme(
    primary = EmeraldDark,
    onPrimary = PureWhite,
    primaryContainer = ColorTokens.LightEmeraldContainer,
    onPrimaryContainer = ColorTokens.LightEmeraldOnContainer,
    secondary = ColorTokens.LightBlueAccent,
    onSecondary = PureWhite,
    secondaryContainer = ColorTokens.LightBlueContainer,
    onSecondaryContainer = LightOnSurface,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightCard,
    onSurfaceVariant = LightOnMuted,
    outline = ColorTokens.LightOutline,
    error = ErrorCoral,
    onError = PureWhite
)

private object ColorTokens {
    val LightEmeraldContainer = androidx.compose.ui.graphics.Color(0xFFD1FAE5)
    val LightEmeraldOnContainer = androidx.compose.ui.graphics.Color(0xFF064E3B)
    val LightBlueAccent = androidx.compose.ui.graphics.Color(0xFF0284C7)
    val LightBlueContainer = androidx.compose.ui.graphics.Color(0xFFE0F2FE)
    val LightOutline = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
}

val AlawniShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun AlawniVoiceTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AlawniDarkColorScheme else AlawniLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AlawniShapes,
        content = content
    )
}
