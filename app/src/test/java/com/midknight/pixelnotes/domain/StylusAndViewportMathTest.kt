package com.midknight.pixelnotes.domain

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StylusAndViewportMathTest {

    @Test
    fun mapStylusPressureIsStrictlyMonotonicAcrossFullRange() {
        val samples = listOf(0f, 0.05f, 0.1f, 0.19f, 0.2f, 0.35f, 0.5f, 0.75f, 1f)
        val mapped = samples.map { mapStylusPressure(it) }

        assertEquals(0.28f, mapped.first(), 0.001f)
        assertEquals(1.0f, mapped.last(), 0.001f)
        for (i in 0 until mapped.lastIndex) {
            assertTrue(
                "Expected mapped[${i + 1}] (${mapped[i + 1]}) > mapped[$i] (${mapped[i]})",
                mapped[i + 1] > mapped[i]
            )
        }
    }

    @Test
    fun smoothStylusPressureIgnoresZeroLiftSpikesAndBlendsPositiveSamples() {
        assertEquals(0.6f, smoothStylusPressure(0.6f, 0f), 0.001f)
        assertEquals(0.6f, smoothStylusPressure(0.6f, -0.2f), 0.001f)
        val blended = smoothStylusPressure(0.4f, 0.8f)
        assertTrue(blended > 0.4f && blended < 0.8f)
    }

    @Test
    fun palmRejectionAndMultiTouchCooldownRespectWindows() {
        assertFalse(isPalmRejectedByStylus(nowMs = 1000L, lastStylusSeenMs = 0L))
        assertTrue(isPalmRejectedByStylus(nowMs = 1200L, lastStylusSeenMs = 1000L, windowMs = 350L))
        assertFalse(isPalmRejectedByStylus(nowMs = 1400L, lastStylusSeenMs = 1000L, windowMs = 350L))

        assertFalse(isMultiTouchCooldownActive(nowMs = 1000L, lastMultiTouchEndMs = 0L))
        assertTrue(isMultiTouchCooldownActive(nowMs = 1150L, lastMultiTouchEndMs = 1000L, cooldownMs = 240L))
        assertFalse(isMultiTouchCooldownActive(nowMs = 1300L, lastMultiTouchEndMs = 1000L, cooldownMs = 240L))
    }

    @Test
    fun findIntersectingStrokesDetectsSegmentMidpointsOnLongLines() {
        val longLine = StrokeData(
            points = listOf(PointData(0f, 0f), PointData(1000f, 0f)),
            colorArgb = 0xFF000000.toInt(),
            strokeWidth = 6f,
            shapeType = 1
        )
        val hitsAtMidpoint = findIntersectingStrokes(
            strokes = listOf(longLine),
            pointX = 500f,
            pointY = 8f,
            eraserRadius = 10f
        )
        assertEquals(1, hitsAtMidpoint.size)

        val missesFarAway = findIntersectingStrokes(
            strokes = listOf(longLine),
            pointX = 500f,
            pointY = 60f,
            eraserRadius = 10f
        )
        assertTrue(missesFarAway.isEmpty())
    }

    @Test
    fun distancePointToSegmentSquaredComputesExactProjection() {
        assertEquals(25f, distancePointToSegmentSquared(50f, 5f, 0f, 0f, 100f, 0f), 0.001f)
        assertEquals(25f, distancePointToSegmentSquared(-3f, 4f, 0f, 0f, 100f, 0f), 0.001f)
        assertEquals(100f, distancePointToSegmentSquared(110f, 0f, 0f, 0f, 100f, 0f), 0.001f)
    }

    @Test
    fun strokeDataBuildsValidPathsForDotsShapesAndFreehand() {
        val dot = StrokeData(listOf(PointData(10f, 10f, 0.5f)), 0xFF000000.toInt(), 8f)
        assertFalse(dot.toPath().isEmpty)
        assertTrue(dot.toPath().getBounds().width > 0f)
        assertFalse(dot.toPressurePath().getBounds().isEmpty)

        val shape = StrokeData(
            points = listOf(PointData(0f, 0f), PointData(100f, 0f), PointData(100f, 100f), PointData(0f, 0f)),
            colorArgb = 0xFF000000.toInt(),
            strokeWidth = 8f,
            shapeType = 1
        )
        assertEquals(100f, shape.toPath().getBounds().width, 0.5f)

        val freehand37 = StrokeData(
            points = (0..36).map { i -> PointData(i * 4f, (i % 5) * 3f, 0.1f + (i / 40f)) },
            colorArgb = 0xFF000000.toInt(),
            strokeWidth = 8f,
            shapeType = 0
        )
        assertFalse(freehand37.toPressurePath().getBounds().isEmpty)
    }

    @Test
    fun paginatedPinchTransformKeepsFocalPointStableAndDelegatesScrollOverflow() {
        val viewport = Size(1000f, 2000f)
        val atRestScroll = computePaginatedPinchTransform(
            currentScale = 1f,
            currentOffset = Offset.Zero,
            zoomChange = 1f,
            panChange = Offset(0f, -120f),
            centroid = Offset(500f, 1000f),
            viewportSize = viewport
        )
        assertEquals(1f, atRestScroll.scale, 0.001f)
        assertEquals(Offset.Zero, atRestScroll.offset)
        assertEquals(120f, atRestScroll.verticalScrollDelta, 0.001f)

        val zoomed = computePaginatedPinchTransform(
            currentScale = 1f,
            currentOffset = Offset.Zero,
            zoomChange = 2f,
            panChange = Offset.Zero,
            centroid = Offset(750f, 1000f),
            viewportSize = viewport
        )
        assertEquals(2f, zoomed.scale, 0.001f)
        assertEquals(-250f, zoomed.offset.x, 0.5f)
        assertEquals(0f, zoomed.offset.y, 0.5f)

        val overflow = computePaginatedPinchTransform(
            currentScale = 2f,
            currentOffset = Offset(0f, 1000f),
            zoomChange = 1f,
            panChange = Offset(0f, 200f),
            centroid = Offset(500f, 1000f),
            viewportSize = viewport
        )
        assertEquals(1000f, overflow.offset.y, 0.001f)
        assertEquals(-100f, overflow.verticalScrollDelta, 0.001f)

        val zoomOut = computePaginatedPinchTransform(
            currentScale = 1.2f,
            currentOffset = Offset(20f, 20f),
            zoomChange = 0.5f,
            panChange = Offset.Zero,
            centroid = Offset(500f, 1000f),
            viewportSize = viewport
        )
        assertEquals(0.85f, zoomOut.scale, 0.001f)
        assertEquals(Offset.Zero, zoomOut.offset)
    }

    @Test
    fun infinitePinchTransformPreservesWorldPointUnderCentroidAndClampsZoom() {
        val centroid = Offset(400f, 300f)
        val initialPan = Offset(100f, 50f)
        val initialZoom = 2f
        val worldBefore = (centroid - initialPan) / initialZoom

        val (newPan, newZoom) = computeInfinitePinchTransform(
            currentZoom = initialZoom,
            currentPan = initialPan,
            zoomChange = 1.5f,
            panChange = Offset.Zero,
            centroid = centroid
        )
        val worldAfter = (centroid - newPan) / newZoom
        assertEquals(3f, newZoom, 0.001f)
        assertEquals(worldBefore.x, worldAfter.x, 0.01f)
        assertEquals(worldBefore.y, worldAfter.y, 0.01f)

        val (_, clampedHigh) = computeInfinitePinchTransform(40f, Offset.Zero, 3f, Offset.Zero, Offset.Zero)
        val (_, clampedLow) = computeInfinitePinchTransform(0.2f, Offset.Zero, 0.1f, Offset.Zero, Offset.Zero)
        assertEquals(50f, clampedHigh, 0.001f)
        assertEquals(0.1f, clampedLow, 0.001f)
    }

    @Test
    fun settlePaginatedScalePreservesZoomOutAndMagnetizesNearOneHundredPercent() {
        assertEquals(0.85f, settlePaginatedScale(0.85f), 0.001f)
        assertEquals(0.90f, settlePaginatedScale(0.90f), 0.001f)
        assertEquals(0.96f, settlePaginatedScale(0.96f), 0.001f)
        assertEquals(1.0f, settlePaginatedScale(0.98f), 0.001f)
        assertEquals(1.0f, settlePaginatedScale(1.02f), 0.001f)
        assertEquals(1.5f, settlePaginatedScale(1.5f), 0.001f)
        assertEquals(0.85f, settlePaginatedScale(0.5f), 0.001f)
        assertEquals(1.0f, settlePaginatedScale(Float.NaN), 0.001f)
    }

    @Test
    fun pinchTransformsIgnoreUnspecifiedAndNonFiniteInputs() {
        val paginated = computePaginatedPinchTransform(
            currentScale = Float.NaN,
            currentOffset = Offset.Unspecified,
            zoomChange = Float.NaN,
            panChange = Offset.Unspecified,
            centroid = Offset.Unspecified,
            viewportSize = Size(1000f, 2000f)
        )
        assertTrue(paginated.scale.isFinite())
        assertTrue(paginated.offset.x.isFinite() && paginated.offset.y.isFinite())
        assertTrue(paginated.verticalScrollDelta.isFinite())

        val (pan, zoom) = computeInfinitePinchTransform(
            currentZoom = Float.NaN,
            currentPan = Offset.Unspecified,
            zoomChange = Float.POSITIVE_INFINITY,
            panChange = Offset.Unspecified,
            centroid = Offset.Unspecified
        )
        assertTrue(zoom.isFinite())
        assertTrue(pan.x.isFinite() && pan.y.isFinite())
    }
}
