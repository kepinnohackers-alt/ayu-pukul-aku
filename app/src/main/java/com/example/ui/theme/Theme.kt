package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val OpticXDarkColorScheme = darkColorScheme(
    primary = HasselbladOrange,
    onPrimary = ObsidianBlack,
    primaryContainer = SlateGlass,
    onPrimaryContainer = IceWhite,
    secondary = ZeissAzure,
    onSecondary = IceWhite,
    secondaryContainer = ElevatedCarbon,
    onSecondaryContainer = TitaniumSilver,
    tertiary = TelemetryGreen,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = IceWhite,
    surface = CarbonSurface,
    onSurface = IceWhite,
    surfaceVariant = SlateGlass,
    onSurfaceVariant = TitaniumSilver,
    outline = HairlineBorder,
    error = ErrorCrimson,
    onError = ObsidianBlack
)

@Composable
fun OpticXProTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = OpticXDarkColorScheme,
        typography = AppTypography,
        content = content
    )
}
