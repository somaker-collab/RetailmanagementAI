package com.example.retailflow.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RetailFlowLightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = PrimaryBlueSoft,
    onPrimaryContainer = PrimaryBlueDark,
    secondary = SlateDark,
    onSecondary = Color.White,
    secondaryContainer = SurfaceMuted,
    onSecondaryContainer = SlateDark,
    tertiary = PurpleText,
    onTertiary = Color.White,
    tertiaryContainer = PurpleBg,
    onTertiaryContainer = PurpleText,
    background = CanvasBackground,
    onBackground = SlateDark,
    surface = CardSurface,
    onSurface = SlateDark,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = SlateMuted,
    outline = InputBorder,
    outlineVariant = BorderLight,
    error = ErrorRedText,
    onError = Color.White,
    errorContainer = ErrorRedBg,
    onErrorContainer = ErrorRedText
)

@Composable
fun RetailFlowTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RetailFlowLightColorScheme,
        typography = RetailFlowTypography,
        shapes = RetailFlowShapes,
        content = content
    )
}
