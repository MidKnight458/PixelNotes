package com.midknight.pixelnotes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ShapeDetectorTest {
    @Test
    fun returnsNullForTooFewPoints() {
        val shortStroke = (0..5).map { PointData(it * 10f, it * 10f, 1f) }
        assertNull(detectAndSnapShape(shortStroke))
    }

    @Test
    fun snapsStraightLine() {
        val points = (0..20).map { PointData(it * 10f, 50f + (it % 2), 1f) }
        val snapped = detectAndSnapShape(points)
        assertNotNull(snapped)
        assertEquals(2, snapped!!.size)
        assertEquals(points.first(), snapped.first())
        assertEquals(points.last(), snapped.last())
    }

    @Test
    fun snapsAxisAlignedRectangle() {
        val points = mutableListOf<PointData>()
        for (i in 0..10) points.add(PointData(i * 10f, 0f, 1f))
        for (i in 0..10) points.add(PointData(100f, i * 10f, 1f))
        for (i in 10 downTo 0) points.add(PointData(i * 10f, 100f, 1f))
        for (i in 10 downTo 0) points.add(PointData(0f, i * 10f, 1f))

        val snapped = detectAndSnapShape(points)
        assertNotNull(snapped)
        assertEquals(5, snapped!!.size)
        assertEquals(snapped.first(), snapped.last())
    }

    @Test
    fun snapsCircleToOvalPoints() {
        val points = (0..36).map { i ->
            val angle = i * 10.0 * PI / 180.0
            PointData((100.0 + 50.0 * cos(angle)).toFloat(), (100.0 + 50.0 * sin(angle)).toFloat(), 1f)
        }
        val snapped = detectAndSnapShape(points)
        assertNotNull(snapped)
        assertEquals(37, snapped!!.size)
    }
}
