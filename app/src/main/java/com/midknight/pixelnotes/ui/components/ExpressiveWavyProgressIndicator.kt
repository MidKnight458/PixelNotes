package com.midknight.pixelnotes.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ExpressiveWavyProgressIndicator(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    strokeWidth: Dp = 4.dp,
    amplitude: Dp = 3.5.dp,
    wavelength: Dp = 28.dp
) {
    val animatorsEnabled = remember {
        try {
            ValueAnimator.areAnimatorsEnabled()
        } catch (_: Throwable) {
            true
        }
    }

    val phase = if (animatorsEnabled) {
        val transition = rememberInfiniteTransition(label = "wavyProgressPhase")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavyPhase"
        )
        animated
    } else {
        0f
    }

    val indeterminateOffset = if (progress == null && animatorsEnabled) {
        val transition = rememberInfiniteTransition(label = "wavyIndeterminate")
        val animated by transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavyOffset"
        )
        animated
    } else {
        0.2f
    }

    val clampedProgress = progress?.coerceIn(0f, 1f)
    val semanticsModifier = if (clampedProgress != null) {
        modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(clampedProgress, 0f..1f)
        }
    } else {
        modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        }
    }

    Canvas(
        modifier = semanticsModifier
            .fillMaxWidth()
            .height(amplitude * 2f + strokeWidth + 4.dp)
    ) {
        val strokePx = strokeWidth.toPx()
        val maxAmpPx = if (animatorsEnabled) amplitude.toPx() else 0f
        val wavePx = wavelength.toPx().coerceAtLeast(12f)
        val centerY = size.height / 2f
        val usableStart = strokePx / 2f
        val usableEnd = (size.width - strokePx / 2f).coerceAtLeast(usableStart + 1f)
        val usableWidth = usableEnd - usableStart
        val gapPx = strokePx * 1.9f

        val activeStart: Float
        val activeEnd: Float
        val activeAmp: Float

        if (clampedProgress != null) {
            activeStart = usableStart
            activeEnd = usableStart + usableWidth * clampedProgress
            activeAmp = when {
                clampedProgress <= 0.02f || clampedProgress >= 0.995f -> 0f
                clampedProgress < 0.08f -> maxAmpPx * ((clampedProgress - 0.02f) / 0.06f)
                else -> maxAmpPx
            }
        } else {
            val segWidth = usableWidth * 0.42f
            val rawStart = usableStart + usableWidth * indeterminateOffset
            val rawEnd = rawStart + segWidth
            activeStart = rawStart.coerceIn(usableStart, usableEnd)
            activeEnd = rawEnd.coerceIn(usableStart, usableEnd)
            activeAmp = maxAmpPx
        }

        if (clampedProgress != null) {
            val trackStart = if (clampedProgress > 0f) {
                (activeEnd + gapPx).coerceAtMost(usableEnd)
            } else {
                usableStart
            }
            if (usableEnd > trackStart + 1f) {
                drawLine(
                    color = trackColor,
                    start = Offset(trackStart, centerY),
                    end = Offset(usableEnd, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
            if (clampedProgress < 0.995f) {
                drawCircle(
                    color = color,
                    radius = strokePx / 2f,
                    center = Offset(usableEnd, centerY)
                )
            }
        } else {
            if (activeStart > usableStart + gapPx) {
                drawLine(
                    color = trackColor,
                    start = Offset(usableStart, centerY),
                    end = Offset(activeStart - gapPx, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
            if (usableEnd > activeEnd + gapPx) {
                drawLine(
                    color = trackColor,
                    start = Offset(activeEnd + gapPx, centerY),
                    end = Offset(usableEnd, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }

        if (activeEnd > activeStart + 0.5f) {
            if (activeAmp <= 0.25f) {
                drawLine(
                    color = color,
                    start = Offset(activeStart, centerY),
                    end = Offset(activeEnd, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            } else {
                val path = Path()
                val step = 3f
                var x = activeStart
                val startY = centerY + sin(((x - usableStart) / wavePx) * 2f * PI.toFloat() - phase) * activeAmp
                path.moveTo(x, startY)
                x += step
                while (x < activeEnd) {
                    val y = centerY + sin(((x - usableStart) / wavePx) * 2f * PI.toFloat() - phase) * activeAmp
                    path.lineTo(x, y)
                    x += step
                }
                val endY = centerY + sin(((activeEnd - usableStart) / wavePx) * 2f * PI.toFloat() - phase) * activeAmp
                path.lineTo(activeEnd, endY)
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}
