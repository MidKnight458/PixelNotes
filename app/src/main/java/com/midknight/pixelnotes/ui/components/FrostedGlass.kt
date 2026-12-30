package com.midknight.pixelnotes.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

enum class GlassSurfaceTone {
    STANDARD,
    ELEVATED,
    PRIMARY_TINT,
    SECONDARY_TINT,
    ERROR_TINT
}

@Composable
private fun glassBaseColor(tone: GlassSurfaceTone): Color {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        GlassSurfaceTone.STANDARD -> scheme.surfaceContainerHigh
        GlassSurfaceTone.ELEVATED -> scheme.surfaceContainerLow
        GlassSurfaceTone.PRIMARY_TINT -> scheme.primaryContainer
        GlassSurfaceTone.SECONDARY_TINT -> scheme.secondaryContainer
        GlassSurfaceTone.ERROR_TINT -> scheme.errorContainer
    }
}

@Composable
private fun glassContentColor(tone: GlassSurfaceTone): Color {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        GlassSurfaceTone.STANDARD,
        GlassSurfaceTone.ELEVATED -> scheme.onSurface
        GlassSurfaceTone.PRIMARY_TINT -> scheme.onPrimaryContainer
        GlassSurfaceTone.SECONDARY_TINT -> scheme.onSecondaryContainer
        GlassSurfaceTone.ERROR_TINT -> scheme.onErrorContainer
    }
}

@Composable
fun pixelGlassStyle(
    tone: GlassSurfaceTone = GlassSurfaceTone.STANDARD,
    blurRadius: Dp = 20.dp
): HazeStyle {
    val baseColor = glassBaseColor(tone)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tintAlpha = when (tone) {
        GlassSurfaceTone.PRIMARY_TINT,
        GlassSurfaceTone.ERROR_TINT -> if (isDark) 0.78f else 0.82f
        else -> if (isDark) 0.64f else 0.72f
    }
    return HazeStyle(
        backgroundColor = baseColor,
        tint = HazeTint(baseColor.copy(alpha = tintAlpha)),
        blurRadius = blurRadius,
        noiseFactor = 0.04f,
        fallbackTint = HazeTint(baseColor.copy(alpha = 0.92f))
    )
}

@Composable
fun pixelGlassBorder(
    tone: GlassSurfaceTone = GlassSurfaceTone.STANDARD
): BorderStroke {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val topAlpha = when (tone) {
        GlassSurfaceTone.PRIMARY_TINT,
        GlassSurfaceTone.SECONDARY_TINT,
        GlassSurfaceTone.ERROR_TINT -> if (isDark) 0.20f else 0.50f
        else -> if (isDark) 0.16f else 0.55f
    }
    val bottomAlpha = if (isDark) 0.22f else 0.28f
    return BorderStroke(
        width = 1.dp,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = topAlpha),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = bottomAlpha)
            )
        )
    )
}

@Composable
fun Modifier.pixelGlassEffect(
    hazeState: HazeState?,
    shape: Shape,
    tone: GlassSurfaceTone = GlassSurfaceTone.STANDARD,
    blurRadius: Dp = 20.dp
): Modifier {
    val baseColor = glassBaseColor(tone)
    return if (hazeState != null) {
        this
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = pixelGlassStyle(tone = tone, blurRadius = blurRadius)
            )
    } else {
        this
            .clip(shape)
            .background(baseColor.copy(alpha = 0.92f))
    }
}

@Composable
fun FrostedGlassSurface(
    hazeState: HazeState?,
    shape: Shape,
    modifier: Modifier = Modifier,
    tone: GlassSurfaceTone = GlassSurfaceTone.STANDARD,
    blurRadius: Dp = 20.dp,
    shadowElevation: Dp = 4.dp,
    contentColor: Color = contentColorFor(glassBaseColor(tone)).takeIf { it != Color.Unspecified }
        ?: glassContentColor(tone),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        contentColor = contentColor,
        shadowElevation = shadowElevation,
        border = pixelGlassBorder(tone)
    ) {
        Box(
            modifier = Modifier.pixelGlassEffect(
                hazeState = hazeState,
                shape = shape,
                tone = tone,
                blurRadius = blurRadius
            ),
            propagateMinConstraints = true
        ) {
            content()
        }
    }
}

@Composable
fun FrostedGlassSurface(
    onClick: () -> Unit,
    hazeState: HazeState?,
    shape: Shape,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: GlassSurfaceTone = GlassSurfaceTone.STANDARD,
    blurRadius: Dp = 20.dp,
    shadowElevation: Dp = 4.dp,
    contentColor: Color = contentColorFor(glassBaseColor(tone)).takeIf { it != Color.Unspecified }
        ?: glassContentColor(tone),
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        contentColor = contentColor,
        shadowElevation = shadowElevation,
        border = pixelGlassBorder(tone)
    ) {
        Box(
            modifier = Modifier.pixelGlassEffect(
                hazeState = hazeState,
                shape = shape,
                tone = tone,
                blurRadius = blurRadius
            ),
            propagateMinConstraints = true
        ) {
            content()
        }
    }
}

@Composable
fun ApplyDialogWindowBlur(blurRadiusDp: Dp = 18.dp) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    val blurPx = with(LocalDensity.current) { blurRadiusDp.roundToPx() }
    DisposableEffect(window, blurPx) {
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = blurPx
                }
                window.setBackgroundBlurRadius(blurPx)
                window.setDimAmount(0.28f)
            }
        }
        onDispose {}
    }
}
