package com.midknight.pixelnotes.domain

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import kotlin.math.hypot

data class PointData(val x: Float, val y: Float, val p: Float = 1f)

data class StrokeData(
    val points: List<PointData>,
    val colorArgb: Int,
    val strokeWidth: Float,
    val isEraser: Boolean = false,
    val isHighlighter: Boolean = false,
    val shapeType: Int = 0,
    val id: String = java.util.UUID.randomUUID().toString()
) {
    @Transient
    private var memoizedPath: Path? = null

    @Transient
    private var memoizedBounds: Rect? = null

    @Transient
    private var memoizedPressurePath: Path? = null

    fun invalidateCache() {
        memoizedPath = null
        memoizedBounds = null
        memoizedPressurePath = null
    }

    fun toPath(): Path {
        memoizedPath?.let { return it }

        val path = Path()
        if (points.isEmpty()) return path

        path.moveTo(points.first().x, points.first().y)

        if (points.size == 1) {
            path.lineTo(points.first().x + 0.01f, points.first().y)
        } else if (shapeType != 0) {
            for (i in 1 until points.size) {
                path.lineTo(points[i].x, points[i].y)
            }
        } else {
            var prevX = points.first().x
            var prevY = points.first().y

            for (i in 1 until points.size) {
                val currentX = points[i].x
                val currentY = points[i].y
                val midX = (prevX + currentX) / 2f
                val midY = (prevY + currentY) / 2f

                path.quadraticTo(prevX, prevY, midX, midY)
                prevX = currentX
                prevY = currentY
            }
            path.lineTo(prevX, prevY)
        }

        memoizedPath = path
        return path
    }

    fun toPressurePath(): Path {
        memoizedPressurePath?.let { return it }

        val path = Path()
        val minStep = maxOf(0.8f, strokeWidth * 0.12f)
        val filtered = mutableListOf<PointData>()
        if (points.isNotEmpty()) {
            filtered.add(points.first())
            var lastKept = points.first()
            for (i in 1 until points.size) {
                val candidate = points[i]
                val dist = hypot(candidate.x - lastKept.x, candidate.y - lastKept.y)
                if (dist >= minStep || i == points.lastIndex) {
                    if (i == points.lastIndex && dist < 0.001f && filtered.size > 1) {
                        filtered[filtered.lastIndex] = candidate
                    } else {
                        filtered.add(candidate)
                        lastKept = candidate
                    }
                }
            }
        }

        if (filtered.size < 2) {
            if (filtered.size == 1) {
                val p = filtered[0]
                val r = (strokeWidth * mapStylusPressure(p.p)) / 2f
                path.addOval(Rect(p.x - r, p.y - r, p.x + r, p.y + r))
            }
            memoizedPressurePath = path
            return path
        }

        val leftPoints = mutableListOf<Offset>()
        val rightPoints = mutableListOf<Offset>()
        var lastNx = 0f
        var lastNy = 1f

        for (i in filtered.indices) {
            val curr = filtered[i]
            val prev = if (i > 0) filtered[i - 1] else null
            val next = if (i < filtered.lastIndex) filtered[i + 1] else null

            var tx = 0f
            var ty = 0f
            if (prev != null) {
                val dx1 = curr.x - prev.x
                val dy1 = curr.y - prev.y
                val m1 = hypot(dx1, dy1)
                if (m1 > 0.0001f) {
                    tx += dx1 / m1
                    ty += dy1 / m1
                }
            }
            if (next != null) {
                val dx2 = next.x - curr.x
                val dy2 = next.y - curr.y
                val m2 = hypot(dx2, dy2)
                if (m2 > 0.0001f) {
                    tx += dx2 / m2
                    ty += dy2 / m2
                }
            }

            val mag = hypot(tx, ty)
            val nx: Float
            val ny: Float
            if (mag > 0.0001f) {
                nx = -ty / mag
                ny = tx / mag
                lastNx = nx
                lastNy = ny
            } else {
                nx = lastNx
                ny = lastNy
            }

            val r = (strokeWidth * mapStylusPressure(curr.p)) / 2f
            leftPoints.add(Offset(curr.x + nx * r, curr.y + ny * r))
            rightPoints.add(Offset(curr.x - nx * r, curr.y - ny * r))
        }

        if (leftPoints.isEmpty() || rightPoints.isEmpty()) return path

        path.moveTo(leftPoints[0].x, leftPoints[0].y)
        for (i in 1 until leftPoints.size) {
            val p = leftPoints[i]
            val prev = leftPoints[i - 1]
            path.quadraticTo(prev.x, prev.y, (p.x + prev.x) / 2f, (p.y + prev.y) / 2f)
        }
        path.lineTo(leftPoints.last().x, leftPoints.last().y)

        val rp = rightPoints.reversed()
        path.lineTo(rp[0].x, rp[0].y)
        for (i in 1 until rp.size) {
            val p = rp[i]
            val prev = rp[i - 1]
            path.quadraticTo(prev.x, prev.y, (p.x + prev.x) / 2f, (p.y + prev.y) / 2f)
        }
        path.lineTo(rp.last().x, rp.last().y)
        path.close()

        val startP = filtered.first()
        val startR = (strokeWidth * mapStylusPressure(startP.p)) / 2f
        path.addOval(Rect(startP.x - startR, startP.y - startR, startP.x + startR, startP.y + startR))

        val endP = filtered.last()
        val endR = (strokeWidth * mapStylusPressure(endP.p)) / 2f
        path.addOval(Rect(endP.x - endR, endP.y - endR, endP.x + endR, endP.y + endR))

        memoizedPressurePath = path
        return path
    }

    fun getBounds(): Rect {
        memoizedBounds?.let { return it }

        if (points.isEmpty()) return Rect.Zero
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        points.forEach {
            if (it.x < minX) minX = it.x
            if (it.x > maxX) maxX = it.x
            if (it.y < minY) minY = it.y
            if (it.y > maxY) maxY = it.y
        }
        val bounds = Rect(minX, minY, maxX, maxY)
        memoizedBounds = bounds
        return bounds
    }

    fun translate(dx: Float, dy: Float): StrokeData {
        return this.copy(points = points.map { PointData(it.x + dx, it.y + dy, it.p) })
    }
}

fun isPointInPolygon(point: PointData, polygon: List<PointData>): Boolean {
    var isInside = false
    var j = polygon.size - 1
    for (i in polygon.indices) {
        val pi = polygon[i]
        val pj = polygon[j]
        if (((pi.y > point.y) != (pj.y > point.y)) && (point.x < (pj.x - pi.x) * (point.y - pi.y) / (pj.y - pi.y) + pi.x)) {
            isInside = !isInside
        }
        j = i
    }
    return isInside
}

fun isPointInRect(point: PointData, p1: PointData, p2: PointData): Boolean {
    val minX = minOf(p1.x, p2.x)
    val maxX = maxOf(p1.x, p2.x)
    val minY = minOf(p1.y, p2.y)
    val maxY = maxOf(p1.y, p2.y)
    return point.x in minX..maxX && point.y in minY..maxY
}

class LivePressureStrokeBuilder(
    private val strokeWidth: Float
) {
    val path: Path = Path()
    private var lastPoint: PointData? = null
    private var lastRadius: Float = 0f
    private var hasSegment: Boolean = false

    fun reset(startPoint: PointData) {
        path.reset()
        val r = (strokeWidth * mapStylusPressure(startPoint.p)) / 2f
        path.addOval(Rect(startPoint.x - r, startPoint.y - r, startPoint.x + r, startPoint.y + r))
        lastPoint = startPoint
        lastRadius = r
        hasSegment = false
    }

    fun append(point: PointData): Boolean {
        val prev = lastPoint ?: run {
            reset(point)
            return true
        }
        val dx = point.x - prev.x
        val dy = point.y - prev.y
        val dist = hypot(dx, dy)
        val minStep = maxOf(0.8f, strokeWidth * 0.12f)
        if (dist < minStep) return false

        val r = (strokeWidth * mapStylusPressure(point.p)) / 2f
        val nx = -dy / dist
        val ny = dx / dist

        val quad = Path().apply {
            moveTo(prev.x + nx * lastRadius, prev.y + ny * lastRadius)
            lineTo(point.x + nx * r, point.y + ny * r)
            lineTo(point.x - nx * r, point.y - ny * r)
            lineTo(prev.x - nx * lastRadius, prev.y - ny * lastRadius)
            close()
        }
        path.addPath(quad)
        path.addOval(Rect(point.x - r, point.y - r, point.x + r, point.y + r))
        lastPoint = point
        lastRadius = r
        hasSegment = true
        return true
    }

    fun clear() {
        path.reset()
        lastPoint = null
        lastRadius = 0f
        hasSegment = false
    }

    fun isNotEmpty(): Boolean = lastPoint != null
    fun hasSegments(): Boolean = hasSegment
}
