package com.midknight.pixelnotes.domain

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
class GeometryAndAudioFocusTest {

    @Test
    fun computeInsertedImageSizePreservesAspectRatioForAllFormats() {
        val (wWide, hWide) = computeInsertedImageSize(1920, 1080)
        assertEquals(16f / 9f, wWide / hWide, 0.01f)

        val (wTall, hTall) = computeInsertedImageSize(1080, 1920)
        assertEquals(9f / 16f, wTall / hTall, 0.01f)

        val (w43, h43) = computeInsertedImageSize(1600, 1200)
        assertEquals(4f / 3f, w43 / h43, 0.01f)

        val (wSq, hSq) = computeInsertedImageSize(500, 500)
        assertEquals(1f, wSq / hSq, 0.01f)

        val (wFallback, hFallback) = computeInsertedImageSize(0, 0)
        assertEquals(600f, wFallback, 0.01f)
        assertEquals(600f, hFallback, 0.01f)
    }

    @Test
    fun findIntersectingStrokesMatchesExactEdgeRadius() {
        val stroke = StrokeData(
            points = listOf(PointData(100f, 100f), PointData(300f, 100f)),
            colorArgb = 0xFF000000.toInt(),
            strokeWidth = 20f
        )
        val exactEdgeHits = findIntersectingStrokes(listOf(stroke), 200f, 119f, eraserRadius = 10f)
        assertEquals(1, exactEdgeHits.size)

        val outsideHits = findIntersectingStrokes(listOf(stroke), 200f, 125f, eraserRadius = 10f)
        assertTrue(outsideHits.isEmpty())
    }

    @Test
    fun livePressureStrokeBuilderAppendsSegmentsIncrementally() {
        val builder = LivePressureStrokeBuilder(strokeWidth = 10f)
        assertFalse(builder.isNotEmpty())
        builder.reset(PointData(10f, 10f, 0.5f))
        assertTrue(builder.isNotEmpty())
        assertFalse(builder.hasSegments())

        val added = builder.append(PointData(30f, 25f, 0.8f))
        assertTrue(added)
        assertTrue(builder.hasSegments())

        val ignoredMicro = builder.append(PointData(30.1f, 25.1f, 0.8f))
        assertFalse(ignoredMicro)

        builder.clear()
        assertFalse(builder.isNotEmpty())
    }

    @Test
    fun audioFocusTransformsZoomIntoLinkedRegionWithinBounds() {
        val vp = Size(1280f, 800f)
        val (pageScale, pageOffset) = computePaginatedFocusTransform(
            anchorX = 800f,
            anchorY = 1200f,
            anchorWidth = 200f,
            anchorHeight = 150f,
            viewportSize = vp
        )
        assertTrue(pageScale >= 1.9f && pageScale <= 3.2f)
        assertTrue(pageOffset.x < 0f)
        assertTrue(pageOffset.y < 0f)

        val (infPan, infZoom) = computeInfiniteFocusTransform(
            anchorX = 600f,
            anchorY = 400f,
            anchorWidth = 250f,
            anchorHeight = 200f,
            viewportSize = vp
        )
        assertTrue(infZoom in 0.6f..6f)
        assertTrue(infPan.x.isFinite() && infPan.y.isFinite())
    }
}
