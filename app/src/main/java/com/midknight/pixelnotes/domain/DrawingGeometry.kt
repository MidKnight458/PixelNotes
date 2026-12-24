package com.midknight.pixelnotes.domain

import java.util.Locale
import kotlin.math.hypot

enum class SelectionCorner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

fun findIntersectingStrokes(
    strokes: List<StrokeData>,
    pointX: Float,
    pointY: Float,
    eraserRadius: Float
): List<StrokeData> {
    if (eraserRadius <= 0f) return emptyList()
    val hitRadiusSq = eraserRadius * eraserRadius
    return strokes.filter { stroke ->
        !stroke.isEraser && stroke.points.any { p ->
            val dx = p.x - pointX
            val dy = p.y - pointY
            (dx * dx + dy * dy) < hitRadiusSq
        }
    }
}

fun hitTestSelectionCorner(
    touchX: Float,
    touchY: Float,
    boundsLeft: Float,
    boundsTop: Float,
    boundsRight: Float,
    boundsBottom: Float,
    pad: Float,
    hitRadius: Float
): SelectionCorner? {
    val left = boundsLeft - pad
    val top = boundsTop - pad
    val right = boundsRight + pad
    val bottom = boundsBottom + pad
    return when {
        hypot(touchX - left, touchY - top) < hitRadius -> SelectionCorner.TOP_LEFT
        hypot(touchX - right, touchY - top) < hitRadius -> SelectionCorner.TOP_RIGHT
        hypot(touchX - left, touchY - bottom) < hitRadius -> SelectionCorner.BOTTOM_LEFT
        hypot(touchX - right, touchY - bottom) < hitRadius -> SelectionCorner.BOTTOM_RIGHT
        else -> null
    }
}

fun isInsideSelectionBox(
    touchX: Float,
    touchY: Float,
    boundsLeft: Float,
    boundsTop: Float,
    boundsRight: Float,
    boundsBottom: Float,
    pad: Float,
    slop: Float = 40f
): Boolean {
    val left = boundsLeft - pad - slop
    val top = boundsTop - pad - slop
    val right = boundsRight + pad + slop
    val bottom = boundsBottom + pad + slop
    return touchX in left..right && touchY in top..bottom
}

fun formatAudioDuration(durationMs: Long): String {
    val clampedSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
    val minutes = clampedSeconds / 60L
    val seconds = clampedSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
