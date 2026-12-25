package com.midknight.pixelnotes.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.midknight.pixelnotes.features.appearance.AppAppearanceState
import com.midknight.pixelnotes.features.appearance.AppColorPalette
import com.midknight.pixelnotes.features.appearance.ThemeMode

@Composable
fun PixelNotesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    appearanceState: AppAppearanceState? = null,
    supportsDynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    content: @Composable () -> Unit
) {
    val resolvedDarkTheme = when (appearanceState?.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        null -> darkTheme
    }
    val useDynamic = (appearanceState?.followSystemColors ?: dynamicColor) && supportsDynamicColor
    val palette = appearanceState?.colorPalette ?: AppColorPalette.COBALT_BLUE

    val baseScheme = if (useDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (resolvedDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        colorSchemeForPalette(palette, resolvedDarkTheme)
    }

    val colorScheme = if (resolvedDarkTheme && appearanceState?.pitchBlackAmoled == true) {
        applyPitchBlackAmoled(baseScheme)
    } else {
        baseScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !resolvedDarkTheme
            controller.isAppearanceLightNavigationBars = !resolvedDarkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = PixelNotesShapes,
        typography = PixelNotesTypography,
        content = content
    )
}
