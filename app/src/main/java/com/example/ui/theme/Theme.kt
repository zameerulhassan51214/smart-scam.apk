package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val SmartScanLightColorScheme = lightColorScheme(
    primary = InkTeal,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = OnTealContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = SlateContainerLight,
    onSecondaryContainer = OnSlateContainerLight,
    tertiary = ScanAmber,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberContainerLight,
    background = PaperBackgroundLight,
    onBackground = InkOnPaperLight,
    surface = PaperSurfaceLight,
    onSurface = InkOnPaperLight,
    surfaceVariant = PaperSurfaceVariantLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PaperSurfaceContainerLowLight,
    surfaceContainer = PaperSurfaceContainerLight,
    surfaceContainerHigh = PaperSurfaceContainerHighLight,
    surfaceContainerHighest = PaperSurfaceContainerHighestLight,
    outline = OutlinePaperLight,
    outlineVariant = OutlineSubtleLight,
    error = ErrorRedLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val SmartScanDarkColorScheme = darkColorScheme(
    primary = InkTealLight,
    onPrimary = Color(0xFF003640),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = OnTealContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = Color(0xFF102A31),
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = OnSlateContainerDark,
    tertiary = ScanAmberLight,
    onTertiary = Color(0xFF4C2000),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    background = PaperBackgroundDark,
    onBackground = InkOnPaperDark,
    surface = PaperSurfaceDark,
    onSurface = InkOnPaperDark,
    surfaceVariant = PaperSurfaceVariantDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = Color(0xFF080E10),
    surfaceContainerLow = PaperSurfaceContainerLowDark,
    surfaceContainer = PaperSurfaceContainerDark,
    surfaceContainerHigh = PaperSurfaceContainerHighDark,
    surfaceContainerHighest = PaperSurfaceContainerHighestDark,
    outline = OutlinePaperDark,
    outlineVariant = OutlineSubtleDark,
    error = ErrorRedDark,
    onError = Color(0xFF690005),
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

@Composable
fun SmartScanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Use our intentional brand palette rather than random wallpaper dynamic colors
    // so the scanner studio identity stays crisp and consistent.
    val colorScheme = if (darkTheme) SmartScanDarkColorScheme else SmartScanLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SmartScanTypography,
        shapes = SmartScanShapes,
        content = content
    )
}
