package com.midknight.pixelnotes.domain

import java.util.Locale
import kotlin.math.hypot

enum class SelectionCorner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

fun distancePointToSegmentSquared(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float
): Float {
    val abx = bx - ax
    val aby = by - ay
    val lenSq = abx * abx + aby * aby
    if (lenSq <= 0.0001f) {
        val dx = px - ax
        val dy = py - ay
        return dx * dx + dy * dy
    }
    val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
    val projX = ax + t * abx
    val projY = ay + t * aby
    val dx = px - projX
    val dy = py - projY
    return dx * dx + dy * dy
}

fun findIntersectingStrokes(
    strokes: List<StrokeData>,
    pointX: Float,
    pointY: Float,
    eraserRadius: Float
): List<StrokeData> {
    if (eraserRadius <= 0f) return emptyList()
    return strokes.filter { stroke ->
        if (stroke.isEraser || stroke.points.isEmpty()) return@filter false
        val effectiveRadius = eraserRadius + stroke.strokeWidth * 0.5f
        val hitRadiusSq = effectiveRadius * effectiveRadius
        if (stroke.points.size == 1) {
            val p = stroke.points.first()
            val dx = p.x - pointX
            val dy = p.y - pointY
            return@filter (dx * dx + dy * dy) <= hitRadiusSq
        }
        for (i in 0 until stroke.points.lastIndex) {
            val a = stroke.points[i]
            val b = stroke.points[i + 1]
            if (distancePointToSegmentSquared(pointX, pointY, a.x, a.y, b.x, b.y) <= hitRadiusSq) {
                return@filter true
            }
        }
        false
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

fun computeInsertedImageSize(
    pixelWidth: Int,
    pixelHeight: Int,
    maxWidth: Float = 720f,
    maxHeight: Float = 820f
): Pair<Float, Float> {
    if (pixelWidth <= 0 || pixelHeight <= 0) return 600f to 600f
    val ratio = pixelWidth.toFloat() / pixelHeight.toFloat()
    var targetWidth = maxWidth
    var targetHeight = targetWidth / ratio
    if (targetHeight > maxHeight) {
        targetHeight = maxHeight
        targetWidth = targetHeight * ratio
    }
    return targetWidth to targetHeight
}
