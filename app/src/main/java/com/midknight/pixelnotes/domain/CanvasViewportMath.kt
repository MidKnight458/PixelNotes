package com.midknight.pixelnotes.domain

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import kotlin.math.pow

data class ViewportTransformResult(
    val scale: Float,
    val offset: Offset,
    val verticalScrollDelta: Float
)

fun mapStylusPressure(rawPressure: Float): Float {
    val clamped = rawPressure.coerceIn(0f, 1f)
    return 0.28f + 0.72f * clamped.toDouble().pow(0.75).toFloat()
}

fun smoothStylusPressure(previousSmoothed: Float, rawPressure: Float): Float {
    if (rawPressure <= 0f) return previousSmoothed.coerceIn(0f, 1f)
    return (previousSmoothed * 0.55f + rawPressure.coerceIn(0f, 1f) * 0.45f).coerceIn(0f, 1f)
}

fun isPalmRejectedByStylus(
    nowMs: Long,
    lastStylusSeenMs: Long,
    windowMs: Long = 350L
): Boolean {
    if (lastStylusSeenMs <= 0L) return false
    val elapsed = nowMs - lastStylusSeenMs
    return elapsed in 0L until windowMs
}

fun isMultiTouchCooldownActive(
    nowMs: Long,
    lastMultiTouchEndMs: Long,
    cooldownMs: Long = 240L
): Boolean {
    if (lastMultiTouchEndMs <= 0L) return false
    val elapsed = nowMs - lastMultiTouchEndMs
    return elapsed in 0L until cooldownMs
}

fun computePaginatedPinchTransform(
    currentScale: Float,
    currentOffset: Offset,
    zoomChange: Float,
    panChange: Offset,
    centroid: Offset,
    viewportSize: Size,
    minScale: Float = 0.85f,
    maxScale: Float = 8f
): ViewportTransformResult {
    val safeCurrentScale = if (currentScale.isFinite() && currentScale > 0f) currentScale else 1f
    val safeZoom = if (zoomChange.isFinite() && zoomChange > 0f) zoomChange else 1f
    val safePan = if (panChange.isSpecified && panChange.x.isFinite() && panChange.y.isFinite()) panChange else Offset.Zero
    val safeOffset = if (currentOffset.isSpecified && currentOffset.x.isFinite() && currentOffset.y.isFinite()) currentOffset else Offset.Zero
    val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
    val safeCentroid = if (centroid.isSpecified && centroid.x.isFinite() && centroid.y.isFinite()) centroid else center
    val newScale = (safeCurrentScale * safeZoom).coerceIn(minScale, maxScale)

    if (newScale <= 1f) {
        return ViewportTransformResult(
            scale = newScale,
            offset = Offset.Zero,
            verticalScrollDelta = -safePan.y
        )
    }

    val effectiveZoom = newScale / safeCurrentScale
    val focal = safeCentroid - center
    val rawOffset = focal + (safeOffset - focal) * effectiveZoom + safePan

    val maxX = (viewportSize.width * (newScale - 1f)) / 2f
    val maxY = (viewportSize.height * (newScale - 1f)) / 2f
    val clampedX = rawOffset.x.coerceIn(-maxX, maxX)
    val clampedY = rawOffset.y.coerceIn(-maxY, maxY)
    val overflowY = rawOffset.y - clampedY
    val scrollDelta = -overflowY / newScale

    return ViewportTransformResult(
        scale = newScale,
        offset = Offset(clampedX, clampedY),
        verticalScrollDelta = scrollDelta
    )
}

fun settlePaginatedScale(
    scale: Float,
    minScale: Float = 0.85f,
    maxScale: Float = 8f
): Float {
    if (!scale.isFinite()) return 1f
    val clamped = scale.coerceIn(minScale, maxScale)
    return if (clamped in 0.97f..1.03f) 1f else clamped
}

fun computeInfinitePinchTransform(
    currentZoom: Float,
    currentPan: Offset,
    zoomChange: Float,
    panChange: Offset,
    centroid: Offset,
    minZoom: Float = 0.1f,
    maxZoom: Float = 50f
): Pair<Offset, Float> {
    val safeCurrentZoom = if (currentZoom.isFinite() && currentZoom > 0f) currentZoom else 1f
    val safeZoom = if (zoomChange.isFinite() && zoomChange > 0f) zoomChange else 1f
    val safePan = if (panChange.isSpecified && panChange.x.isFinite() && panChange.y.isFinite()) panChange else Offset.Zero
    val safeCurrentPan = if (currentPan.isSpecified && currentPan.x.isFinite() && currentPan.y.isFinite()) currentPan else Offset.Zero
    val safeCentroid = if (centroid.isSpecified && centroid.x.isFinite() && centroid.y.isFinite()) centroid else Offset.Zero
    val newZoom = (safeCurrentZoom * safeZoom).coerceIn(minZoom, maxZoom)
    val factor = newZoom / safeCurrentZoom
    val newPan = safeCentroid + (safeCurrentPan - safeCentroid) * factor + safePan
    return newPan to newZoom
}

fun computePaginatedFocusTransform(
    anchorX: Float,
    anchorY: Float,
    anchorWidth: Float,
    anchorHeight: Float,
    viewportSize: Size,
    virtualWidth: Float = 1080f,
    virtualHeight: Float = 1527f,
    minFocusScale: Float = 1.9f,
    maxFocusScale: Float = 3.2f
): Pair<Float, Offset> {
    if (viewportSize.width <= 0f || viewportSize.height <= 0f) return 1f to Offset.Zero
    val safeW = anchorWidth.coerceAtLeast(120f)
    val safeH = anchorHeight.coerceAtLeast(120f)
    val fitW = virtualWidth / (safeW * 2.1f)
    val fitH = virtualHeight / (safeH * 2.1f)
    val scale = minOf(fitW, fitH).coerceIn(minFocusScale, maxFocusScale)

    val normX = (anchorX / virtualWidth).coerceIn(0f, 1f) - 0.5f
    val normY = (anchorY / virtualHeight).coerceIn(0f, 1f) - 0.5f
    val maxX = (viewportSize.width * (scale - 1f)) / 2f
    val maxY = (viewportSize.height * (scale - 1f)) / 2f
    val targetX = (-normX * viewportSize.width * scale).coerceIn(-maxX, maxX)
    val targetY = (-normY * viewportSize.height * scale).coerceIn(-maxY, maxY)
    return scale to Offset(targetX, targetY)
}

fun computeInfiniteFocusTransform(
    anchorX: Float,
    anchorY: Float,
    anchorWidth: Float,
    anchorHeight: Float,
    viewportSize: Size,
    virtualWidth: Float = 1080f
): Pair<Offset, Float> {
    if (viewportSize.width <= 0f || viewportSize.height <= 0f) return Offset.Zero to 1f
    val safeW = anchorWidth.coerceAtLeast(160f)
    val safeH = anchorHeight.coerceAtLeast(160f)
    val targetEffectiveScale = minOf(
        viewportSize.width / (safeW * 2.4f),
        viewportSize.height / (safeH * 2.4f)
    )
    val baseScale = viewportSize.width / virtualWidth
    val zoom = (targetEffectiveScale / baseScale).coerceIn(0.6f, 6f)
    val effectiveScale = baseScale * zoom
    val pan = Offset(
        viewportSize.width / 2f - anchorX * effectiveScale,
        viewportSize.height / 2f - anchorY * effectiveScale
    )
    return pan to zoom
}
