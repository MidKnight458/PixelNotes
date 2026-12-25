package com.midknight.pixelnotes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingGeometryTest {
    @Test
    fun pointInPolygonAndRectDetectContainment() {
        val square = listOf(
            PointData(0f, 0f),
            PointData(100f, 0f),
            PointData(100f, 100f),
            PointData(0f, 100f)
        )
        assertTrue(isPointInPolygon(PointData(50f, 50f), square))
        assertFalse(isPointInPolygon(PointData(150f, 50f), square))

        assertTrue(isPointInRect(PointData(25f, 75f), PointData(0f, 0f), PointData(100f, 100f)))
        assertFalse(isPointInRect(PointData(120f, 50f), PointData(0f, 0f), PointData(100f, 100f)))
    }

    @Test
    fun strokeBoundsAndTranslateUpdateCoordinates() {
        val stroke = StrokeData(
            points = listOf(PointData(10f, 20f), PointData(60f, 80f)),
            colorArgb = -16777216,
            strokeWidth = 5f
        )
        val bounds = stroke.getBounds()
        assertEquals(10f, bounds.left, 0.01f)
        assertEquals(20f, bounds.top, 0.01f)
        assertEquals(60f, bounds.right, 0.01f)
        assertEquals(80f, bounds.bottom, 0.01f)

        val moved = stroke.translate(15f, -5f)
        assertEquals(25f, moved.points.first().x, 0.01f)
        assertEquals(15f, moved.points.first().y, 0.01f)
    }

    @Test
    fun findIntersectingStrokesIgnoresEraserStrokes() {
        val ink = StrokeData(points = listOf(PointData(50f, 50f)), colorArgb = -16777216, strokeWidth = 4f)
        val eraser = StrokeData(points = listOf(PointData(50f, 50f)), colorArgb = 0, strokeWidth = 10f, isEraser = true)
        val farInk = StrokeData(points = listOf(PointData(300f, 300f)), colorArgb = -16777216, strokeWidth = 4f)

        val hits = findIntersectingStrokes(listOf(ink, eraser, farInk), pointX = 52f, pointY = 52f, eraserRadius = 10f)
        assertEquals(1, hits.size)
        assertTrue(hits.first() === ink)
    }

    @Test
    fun selectionCornerAndBoxHitTestingWorkAccurately() {
        assertEquals(
            SelectionCorner.TOP_LEFT,
            hitTestSelectionCorner(90f, 90f, 100f, 100f, 200f, 200f, pad = 10f, hitRadius = 20f)
        )
        assertEquals(
            SelectionCorner.BOTTOM_RIGHT,
            hitTestSelectionCorner(212f, 212f, 100f, 100f, 200f, 200f, pad = 10f, hitRadius = 20f)
        )
        assertNull(hitTestSelectionCorner(150f, 150f, 100f, 100f, 200f, 200f, pad = 10f, hitRadius = 20f))

        assertTrue(isInsideSelectionBox(150f, 150f, 100f, 100f, 200f, 200f, pad = 10f))
        assertFalse(isInsideSelectionBox(300f, 300f, 100f, 100f, 200f, 200f, pad = 10f))
    }

    @Test
    fun formatAudioDurationFormatsMinutesAndSeconds() {
        assertEquals("0:00", formatAudioDuration(-500L))
        assertEquals("0:09", formatAudioDuration(9_500L))
        assertEquals("1:05", formatAudioDuration(65_000L))
        assertEquals("12:34", formatAudioDuration(754_000L))
    }
}
