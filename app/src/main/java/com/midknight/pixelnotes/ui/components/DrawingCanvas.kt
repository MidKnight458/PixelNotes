package com.midknight.pixelnotes.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import coil.compose.rememberAsyncImagePainter
import com.midknight.pixelnotes.data.CustomFont
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.domain.ImageData
import com.midknight.pixelnotes.domain.PointData
import com.midknight.pixelnotes.domain.SelectionCorner
import com.midknight.pixelnotes.domain.StrokeData
import com.midknight.pixelnotes.domain.TextData
import com.midknight.pixelnotes.domain.TypefaceManager
import com.midknight.pixelnotes.domain.ZipSecurity
import com.midknight.pixelnotes.domain.detectAndSnapShape
import com.midknight.pixelnotes.domain.findIntersectingStrokes
import com.midknight.pixelnotes.domain.hitTestSelectionCorner
import com.midknight.pixelnotes.domain.isInsideSelectionBox
import com.midknight.pixelnotes.ui.viewmodels.DrawingTool
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

fun getSelectionBounds(strokes: List<StrokeData>, texts: List<TextData>, images: List<ImageData>): Rect {
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = Float.MIN_VALUE
    var maxY = Float.MIN_VALUE

    strokes.forEach { stroke ->
        val b = stroke.getBounds()
        if (b.left < minX) minX = b.left
        if (b.top < minY) minY = b.top
        if (b.right > maxX) maxX = b.right
        if (b.bottom > maxY) maxY = b.bottom
    }
    val textPaint = android.text.TextPaint()
    texts.forEach { textData ->
        textPaint.textSize = textData.fontSize
        val width = textData.maxWidth.toInt().coerceAtLeast(1)
        val layout = android.text.StaticLayout.Builder.obtain(textData.text, 0, textData.text.length, textPaint, width)
            .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
            .build()
        val textHeight = layout.height.toFloat()
        var actualMaxWidth = 0f
        for (i in 0 until layout.lineCount) {
            actualMaxWidth = maxOf(actualMaxWidth, layout.getLineWidth(i))
        }
        if (textData.x < minX) minX = textData.x
        if (textData.y < minY) minY = textData.y
        if (textData.x + actualMaxWidth > maxX) maxX = textData.x + actualMaxWidth
        if (textData.y + textHeight > maxY) maxY = textData.y + textHeight
    }
    images.forEach { img ->
        if (img.x < minX) minX = img.x
        if (img.y < minY) minY = img.y
        if (img.x + img.width > maxX) maxX = img.x + img.width
        if (img.y + img.height > maxY) maxY = img.y + img.height
    }

    return if (minX == Float.MAX_VALUE) Rect(0f, 0f, 1920f, 1080f) else Rect(minX, minY, maxX, maxY)
}

@Composable
fun DrawingCanvas(
    pageIndex: Int,
    isInfiniteCanvas: Boolean,
    cameraResetTrigger: Int,
    cameraPan: Offset,
    cameraZoom: Float,
    strokes: List<StrokeData>,
    selectedStrokes: List<StrokeData>,
    texts: List<TextData>,
    selectedTexts: List<TextData>,
    images: List<ImageData>,
    selectedImages: List<ImageData>,
    customFonts: List<CustomFont>,
    isSelectionActiveOnPage: Boolean,
    isClipboardEmpty: Boolean,
    selectionMode: Int,
    currentColor: Color,
    currentStrokeWidth: Float,
    currentTool: DrawingTool,
    eraserType: Int,
    fingerDrawingEnabled: Boolean,
    onStrokeAdd: (StrokeData) -> Unit,
    onStrokeRemove: (StrokeData) -> Unit,
    onStrokesRemove: (List<StrokeData>) -> Unit = {},
    onTextToolTap: (Float, Float) -> Unit,
    onTextEdit: (TextData) -> Unit,
    onProcessSelection: (List<PointData>) -> Unit,
    onMoveSelection: (Float, Float) -> Unit,
    onScaleSelection: (Float, Float, Float) -> Unit,
    onCommitSelection: () -> Unit,
    onSelectionLongPress: (Offset) -> Unit,
    onCameraChange: (Offset, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }
    var currentPath by remember { mutableStateOf<Path?>(null) }
    var currentPoints by remember { mutableStateOf(mutableListOf<PointData>()) }
    var lastTapTime by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var trigger by remember { mutableIntStateOf(0) }
    var currentIsEraser by remember { mutableStateOf(false) }
    var processedResetTrigger by remember { mutableIntStateOf(0) }

    val updatedColor by rememberUpdatedState(currentColor)
    val updatedStrokeWidth by rememberUpdatedState(currentStrokeWidth)
    val updatedTool by rememberUpdatedState(currentTool)
    val updatedEraserType by rememberUpdatedState(eraserType)
    val updatedFingerDrawingEnabled by rememberUpdatedState(fingerDrawingEnabled)
    val updatedStrokes by rememberUpdatedState(strokes)
    val updatedTexts by rememberUpdatedState(texts)
    val updatedSelectedStrokes by rememberUpdatedState(selectedStrokes)
    val updatedSelectedTexts by rememberUpdatedState(selectedTexts)
    val updatedSelectedImages by rememberUpdatedState(selectedImages)
    val updatedIsSelectionActive by rememberUpdatedState(isSelectionActiveOnPage)
    val updatedIsClipboardEmpty by rememberUpdatedState(isClipboardEmpty)
    val updatedSelectionMode by rememberUpdatedState(selectionMode)
    val updatedCameraZoom by rememberUpdatedState(cameraZoom)
    val updatedCameraPan by rememberUpdatedState(cameraPan)

    val resolveUri: (String) -> String = { uri ->
        if (uri.startsWith("internal://")) {
            val fileName = ZipSecurity.sanitizeFileName(uri.removePrefix("internal://"), "image.jpg")
            File(context.filesDir, "inserted_images/$fileName").absolutePath
        } else if (uri.contains("inserted_images/")) {
            val fileName = ZipSecurity.sanitizeFileName(uri.substringAfterLast("/"), "image.jpg")
            File(context.filesDir, "inserted_images/$fileName").absolutePath
        } else {
            uri
        }
    }

    val baseImagePainters = images.map { img -> img to rememberAsyncImagePainter(resolveUri(img.uri)) }
    val selectedImagePainters = selectedImages.map { img -> img to rememberAsyncImagePainter(resolveUri(img.uri)) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val virtualWidth = 1080f
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val touches = event.changes.filter { it.pressed }
                        if (touches.isEmpty()) continue

                        val stylusChange = event.changes.find {
                            it.type == PointerType.Stylus ||
                                it.type == PointerType.Eraser ||
                                it.type == PointerType.Mouse
                        }
                        val activePointer = stylusChange ?: if (updatedFingerDrawingEnabled && touches.size == 1) {
                            touches.first()
                        } else {
                            null
                        }

                        val toVirtual: (Offset) -> PointData = { p ->
                            val currentEffectiveScale = (size.width / virtualWidth) * updatedCameraZoom
                            val sVal = if (currentEffectiveScale != 0f) currentEffectiveScale else 1f
                            PointData((p.x - updatedCameraPan.x) / sVal, (p.y - updatedCameraPan.y) / sVal)
                        }

                        if (activePointer != null) {
                            val isStylusOrPointer = stylusChange != null
                            val pass = if (isStylusOrPointer) PointerEventPass.Initial else PointerEventPass.Main
                            val primaryId = activePointer.id
                            val effectiveTool = if (isStylusOrPointer && event.buttons.isSecondaryPressed) {
                                DrawingTool.SELECTION
                            } else {
                                updatedTool
                            }

                            val now = System.currentTimeMillis()
                            val isDoubleTap = (now - lastTapTime) < 300L &&
                                hypot(activePointer.position.x - lastTapPos.x, activePointer.position.y - lastTapPos.y) < 40f
                            lastTapTime = now
                            lastTapPos = activePointer.position

                            if (isDoubleTap) {
                                val tv = toVirtual(activePointer.position)
                                val textPaint = android.text.TextPaint()
                                val hitText = (updatedSelectedTexts + updatedTexts).firstOrNull { textData ->
                                    textPaint.textSize = textData.fontSize
                                    val width = textData.maxWidth.toInt().coerceAtLeast(1)
                                    val layout = android.text.StaticLayout.Builder
                                        .obtain(textData.text, 0, textData.text.length, textPaint, width)
                                        .build()
                                    val textHeight = layout.height.toFloat()
                                    var actualMaxWidth = 0f
                                    for (i in 0 until layout.lineCount) {
                                        actualMaxWidth = maxOf(actualMaxWidth, layout.getLineWidth(i))
                                    }
                                    tv.x >= textData.x &&
                                        tv.x <= textData.x + actualMaxWidth &&
                                        tv.y >= textData.y &&
                                        tv.y <= textData.y + textHeight
                                }
                                if (hitText != null) {
                                    activePointer.consume()
                                    onTextEdit(hitText)
                                    continue
                                }
                            }

                            if (effectiveTool == DrawingTool.TEXT) {
                                val v = toVirtual(activePointer.position)
                                activePointer.consume()
                                onTextToolTap(v.x, v.y)
                                continue
                            }

                            if (effectiveTool == DrawingTool.SELECTION) {
                                val tv = toVirtual(activePointer.position)
                                val touchX = tv.x
                                val touchY = tv.y
                                val bounds = getSelectionBounds(updatedSelectedStrokes, updatedSelectedTexts, updatedSelectedImages)

                                if (updatedIsSelectionActive && bounds.width > 0f) {
                                    val pad = 20f
                                    val safeZoom = if (updatedCameraZoom != 0f) updatedCameraZoom else 1f
                                    val corner = hitTestSelectionCorner(
                                        touchX = touchX,
                                        touchY = touchY,
                                        boundsLeft = bounds.left,
                                        boundsTop = bounds.top,
                                        boundsRight = bounds.right,
                                        boundsBottom = bounds.bottom,
                                        pad = pad,
                                        hitRadius = 80f / safeZoom
                                    )
                                    if (corner != null) {
                                        val pivotX = if (corner == SelectionCorner.TOP_LEFT || corner == SelectionCorner.BOTTOM_LEFT) {
                                            bounds.right + pad
                                        } else {
                                            bounds.left - pad
                                        }
                                        val pivotY = if (corner == SelectionCorner.TOP_LEFT || corner == SelectionCorner.TOP_RIGHT) {
                                            bounds.bottom + pad
                                        } else {
                                            bounds.top - pad
                                        }
                                        var prevDist = hypot(pivotX - touchX, pivotY - touchY)
                                        activePointer.consume()
                                        while (true) {
                                            val evLoop = awaitPointerEvent(pass)
                                            if (!isStylusOrPointer && evLoop.changes.count { it.pressed } > 1) break
                                            val change = evLoop.changes.find { it.id == primaryId }
                                            if (isStylusOrPointer) {
                                                evLoop.changes.forEach { if (it.id != primaryId) it.consume() }
                                            }
                                            if (change == null || !change.pressed) break
                                            val cv = toVirtual(change.position)
                                            val currDist = hypot(pivotX - cv.x, pivotY - cv.y)
                                            val scaleF = if (prevDist != 0f) currDist / prevDist else 1f
                                            if (scaleF in 0.1f..5f) {
                                                onScaleSelection(scaleF, pivotX, pivotY)
                                                prevDist = currDist
                                            }
                                            change.consume()
                                        }
                                        continue
                                    }

                                    if (isInsideSelectionBox(
                                            touchX = touchX,
                                            touchY = touchY,
                                            boundsLeft = bounds.left,
                                            boundsTop = bounds.top,
                                            boundsRight = bounds.right,
                                            boundsBottom = bounds.bottom,
                                            pad = pad
                                        )
                                    ) {
                                        var prevTx = touchX
                                        var prevTy = touchY
                                        var dragStarted = false
                                        activePointer.consume()
                                        while (true) {
                                            val evLoop = withTimeoutOrNull(400) { awaitPointerEvent(pass) }
                                            if (evLoop == null && !dragStarted) {
                                                onSelectionLongPress(activePointer.position)
                                                break
                                            }
                                            val actualEv = evLoop ?: break
                                            if (!isStylusOrPointer && actualEv.changes.count { it.pressed } > 1) break
                                            val change = actualEv.changes.find { it.id == primaryId }
                                            if (isStylusOrPointer) {
                                                actualEv.changes.forEach { if (it.id != primaryId) it.consume() }
                                            }
                                            if (change == null || !change.pressed) break
                                            val cv = toVirtual(change.position)
                                            if (hypot(cv.x - touchX, cv.y - touchY) > 5f) dragStarted = true
                                            if (dragStarted) {
                                                onMoveSelection(cv.x - prevTx, cv.y - prevTy)
                                                prevTx = cv.x
                                                prevTy = cv.y
                                            }
                                            change.consume()
                                        }
                                        continue
                                    }
                                }

                                onCommitSelection()
                                var dragStarted = false
                                var abortedForMultiTouch = false
                                val path = Path().apply { moveTo(touchX, touchY) }
                                val points = mutableListOf(PointData(touchX, touchY, 1f))
                                currentPath = path
                                currentPoints = points
                                activePointer.consume()
                                while (true) {
                                    val evLoop = withTimeoutOrNull(400) { awaitPointerEvent(pass) }
                                    if (evLoop == null && !dragStarted) {
                                        if (updatedIsSelectionActive || !updatedIsClipboardEmpty) {
                                            onSelectionLongPress(activePointer.position)
                                        }
                                        break
                                    }
                                    val actualEv = evLoop ?: break
                                    if (!isStylusOrPointer && actualEv.changes.count { it.pressed } > 1) {
                                        abortedForMultiTouch = true
                                        break
                                    }
                                    val change = actualEv.changes.find { it.id == primaryId }
                                    if (isStylusOrPointer) {
                                        actualEv.changes.forEach { if (it.id != primaryId) it.consume() }
                                    }
                                    if (change == null || !change.pressed) break
                                    val cv = toVirtual(change.position)
                                    if (hypot(cv.x - touchX, cv.y - touchY) > 5f) dragStarted = true
                                    if (dragStarted) {
                                        path.lineTo(cv.x, cv.y)
                                        points.add(PointData(cv.x, cv.y, 1f))
                                        trigger++
                                    }
                                    change.consume()
                                }
                                if (dragStarted && !abortedForMultiTouch) {
                                    if (updatedSelectionMode == 0 && points.size > 2) {
                                        path.lineTo(points.first().x, points.first().y)
                                    }
                                    onProcessSelection(points.toList())
                                }
                                currentPath = null
                                currentPoints = mutableListOf()
                                continue
                            }

                            currentIsEraser = effectiveTool == DrawingTool.ERASER || activePointer.type == PointerType.Eraser
                            val sv = toVirtual(activePointer.position)

                            if (currentIsEraser && updatedEraserType == 1) {
                                val strokesToRemove = mutableSetOf<StrokeData>()
                                var abortedForMultiTouch = false
                                activePointer.consume()
                                while (true) {
                                    val evLoop = awaitPointerEvent(pass)
                                    if (!isStylusOrPointer && evLoop.changes.count { it.pressed } > 1) {
                                        abortedForMultiTouch = true
                                        break
                                    }
                                    val change = evLoop.changes.find { it.id == primaryId }
                                    if (isStylusOrPointer) {
                                        evLoop.changes.forEach { if (it.id != primaryId) it.consume() }
                                    }
                                    if (change == null || !change.pressed) break
                                    val cv = toVirtual(change.position)
                                    val hits = findIntersectingStrokes(
                                        strokes = updatedStrokes,
                                        pointX = cv.x,
                                        pointY = cv.y,
                                        eraserRadius = updatedStrokeWidth / 2f
                                    )
                                    strokesToRemove.addAll(hits)
                                    if (hits.isNotEmpty()) trigger++
                                    change.consume()
                                }
                                if (!abortedForMultiTouch && strokesToRemove.isNotEmpty()) {
                                    haptic.tick()
                                    onStrokesRemove(strokesToRemove.toList())
                                }
                            } else {
                                val initialPressure = if (isStylusOrPointer) {
                                    if (activePointer.pressure > 0f) activePointer.pressure else 0.5f
                                } else {
                                    1f
                                }
                                val path = Path().apply { moveTo(sv.x, sv.y) }
                                val points = mutableListOf(PointData(sv.x, sv.y, initialPressure))
                                var prevX = sv.x
                                var prevY = sv.y
                                currentPath = path
                                currentPoints = points
                                activePointer.consume()
                                var isHoldingShape = false
                                var isZooming = false
                                while (true) {
                                    val evLoop = withTimeoutOrNull(500) { awaitPointerEvent(pass) }
                                    if (evLoop == null) {
                                        if (!isHoldingShape && points.size > 15) {
                                            val snap = detectAndSnapShape(points)
                                            if (snap != null) {
                                                haptic.heavyClick()
                                                isHoldingShape = true
                                                points.clear()
                                                points.addAll(snap)
                                                path.reset()
                                                path.moveTo(points.first().x, points.first().y)
                                                for (i in 1 until points.size) {
                                                    path.lineTo(points[i].x, points[i].y)
                                                }
                                                trigger++
                                            }
                                        }
                                        continue
                                    }
                                    if (!isStylusOrPointer && evLoop.changes.count { it.pressed } > 1) {
                                        isZooming = true
                                        break
                                    }
                                    val change = evLoop.changes.find { it.id == primaryId }
                                    if (isStylusOrPointer) {
                                        evLoop.changes.forEach { if (it.id != primaryId) it.consume() }
                                    }
                                    if (change == null || !change.pressed) break
                                    if (!isHoldingShape) {
                                        val pointPressure = if (isStylusOrPointer) {
                                            if (change.pressure > 0f) change.pressure else 0.5f
                                        } else {
                                            1f
                                        }
                                        change.historical.forEach { h ->
                                            val hv = toVirtual(h.position)
                                            points.add(PointData(hv.x, hv.y, pointPressure))
                                            val midX = (prevX + hv.x) / 2f
                                            val midY = (prevY + hv.y) / 2f
                                            path.quadraticTo(prevX, prevY, midX, midY)
                                            prevX = hv.x
                                            prevY = hv.y
                                        }
                                        val cv = toVirtual(change.position)
                                        points.add(PointData(cv.x, cv.y, pointPressure))
                                        val midX = (prevX + cv.x) / 2f
                                        val midY = (prevY + cv.y) / 2f
                                        path.quadraticTo(prevX, prevY, midX, midY)
                                        prevX = cv.x
                                        prevY = cv.y
                                        trigger++
                                    }
                                    change.consume()
                                }
                                if (!isZooming) {
                                    if (!isHoldingShape) path.lineTo(prevX, prevY)
                                    haptic.tick()
                                    onStrokeAdd(
                                        StrokeData(
                                            points = points.toList(),
                                            colorArgb = updatedColor.toArgb(),
                                            strokeWidth = updatedStrokeWidth,
                                            isEraser = currentIsEraser,
                                            isHighlighter = effectiveTool == DrawingTool.HIGHLIGHTER
                                        )
                                    )
                                }
                                currentPath = null
                                currentPoints = mutableListOf()
                            }
                        } else if (touches.size > 1 && isInfiniteCanvas) {
                            do {
                                val evLoop = awaitPointerEvent(PointerEventPass.Main)
                                val touchCount = evLoop.changes.count { it.pressed && it.type == PointerType.Touch }
                                if (touchCount > 1) {
                                    val zoomChange = evLoop.calculateZoom()
                                    val panChange = evLoop.calculatePan()
                                    val centroid = evLoop.calculateCentroid(useCurrent = false)
                                    val oldZoom = updatedCameraZoom
                                    val newZoom = (updatedCameraZoom * zoomChange).coerceIn(0.1f, 50f)
                                    val zoomFactor = newZoom / (if (oldZoom != 0f) oldZoom else 1f)
                                    val newPan = centroid + (updatedCameraPan - centroid) * zoomFactor + panChange
                                    onCameraChange(newPan, newZoom)
                                    evLoop.changes.forEach { it.consume() }
                                    trigger++
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                }
            }
    ) {
        trigger
        val virtualWidth = 1080f
        val effectiveScale = (size.width / virtualWidth) * cameraZoom
        if (cameraResetTrigger > processedResetTrigger) {
            processedResetTrigger = cameraResetTrigger
            if (isInfiniteCanvas) {
                val b = getSelectionBounds(strokes, texts, images)
                if (b.width > 0f) {
                    val pad = 400f
                    val targetW = b.width + pad * 2
                    val targetH = b.height + pad * 2
                    val desiredEffectiveScale = minOf(size.width / targetW, size.height / targetH)
                    val newZoom = (desiredEffectiveScale / (size.width / virtualWidth)).coerceIn(0.1f, 50f)
                    val newScale = (size.width / virtualWidth) * newZoom
                    val newPan = Offset(size.width / 2f - b.center.x * newScale, size.height / 2f - b.center.y * newScale)
                    onCameraChange(newPan, newZoom)
                } else {
                    onCameraChange(Offset.Zero, 1f)
                }
            } else {
                onCameraChange(Offset.Zero, 1f)
            }
        }

        withTransform({
            translate(cameraPan.x, cameraPan.y)
            scale(scaleX = effectiveScale, scaleY = effectiveScale, pivot = Offset.Zero)
        }) {
            if (isInfiniteCanvas) {
                val gc = Color.LightGray.copy(alpha = 0.3f)
                val sp = 50f
                val th = 2f / (if (cameraZoom != 0f) cameraZoom else 1f)
                for (i in -400..400) {
                    drawLine(gc, Offset(i * sp, -20000f), Offset(i * sp, 20000f), th)
                    drawLine(gc, Offset(-20000f, i * sp), Offset(20000f, i * sp), th)
                }
            } else {
                drawRect(color = Color.LightGray, topLeft = Offset.Zero, size = Size(1080f, 1527f), style = Stroke(width = 2f))
            }

            baseImagePainters.forEach { (img, painter) ->
                translate(left = img.x, top = img.y) {
                    with(painter) { draw(size = Size(img.width, img.height)) }
                }
            }

            drawContext.canvas.nativeCanvas.apply {
                val layerCount = saveLayer(null, null)
                strokes.forEach { s ->
                    val color = if (s.isEraser) Color.Transparent else Color(s.colorArgb).copy(alpha = if (s.isHighlighter) 0.4f else 1f)
                    val blend = if (s.isEraser) BlendMode.Clear else if (s.isHighlighter) BlendMode.Multiply else BlendMode.SrcOver
                    val isShape = s.points.size <= 10 || s.points.size == 37
                    if (isShape || s.isHighlighter) {
                        drawPath(
                            path = s.toPath(),
                            color = color,
                            style = Stroke(width = s.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            blendMode = blend
                        )
                    } else {
                        drawPath(path = s.toPressurePath(), color = color, style = Fill, blendMode = blend)
                    }
                }
                if (updatedIsSelectionActive) {
                    updatedSelectedStrokes.forEach { s ->
                        val color = Color(s.colorArgb).copy(alpha = if (s.isHighlighter) 0.4f else 1f)
                        val blend = if (s.isHighlighter) BlendMode.Multiply else BlendMode.SrcOver
                        val isShape = s.points.size <= 10 || s.points.size == 37
                        if (isShape || s.isHighlighter) {
                            drawPath(
                                path = s.toPath(),
                                color = color,
                                style = Stroke(width = s.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                blendMode = blend
                            )
                        } else {
                            drawPath(path = s.toPressurePath(), color = color, style = Fill, blendMode = blend)
                        }
                    }
                }
                currentPath?.let { path ->
                    if (updatedTool != DrawingTool.SELECTION) {
                        val color = if (currentIsEraser) {
                            Color.Transparent
                        } else {
                            updatedColor.copy(alpha = if (updatedTool == DrawingTool.HIGHLIGHTER) 0.4f else 1f)
                        }
                        val blend = if (currentIsEraser) {
                            BlendMode.Clear
                        } else if (updatedTool == DrawingTool.HIGHLIGHTER) {
                            BlendMode.Multiply
                        } else {
                            BlendMode.SrcOver
                        }
                        val isLiveShape = currentPoints.size <= 10 || currentPoints.size == 37
                        if (updatedTool == DrawingTool.HIGHLIGHTER || isLiveShape) {
                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(width = updatedStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                blendMode = blend
                            )
                        } else if (currentPoints.isNotEmpty()) {
                            val liveS = StrokeData(
                                points = currentPoints.toList(),
                                colorArgb = color.toArgb(),
                                strokeWidth = updatedStrokeWidth,
                                isEraser = currentIsEraser,
                                isHighlighter = false
                            )
                            drawPath(path = liveS.toPressurePath(), color = color, style = Fill, blendMode = blend)
                        }
                    }
                }
                restoreToCount(layerCount)
            }

            texts.forEach { t ->
                val fontInfo = customFonts.find { it.name == t.fontName }
                val tf = TypefaceManager.getTypeface(context, t.fontName, fontInfo?.fileName)
                drawContext.canvas.nativeCanvas.apply {
                    save()
                    translate(t.x, t.y)
                    val textPaint = android.text.TextPaint().apply {
                        color = t.colorArgb
                        textSize = t.fontSize
                        typeface = tf
                        isAntiAlias = true
                    }
                    val width = t.maxWidth.toInt().coerceAtLeast(1)
                    val layout = android.text.StaticLayout.Builder
                        .obtain(t.text, 0, t.text.length, textPaint, width)
                        .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
                        .build()
                    layout.draw(this)
                    restore()
                }
            }

            if (updatedIsSelectionActive) {
                updatedSelectedTexts.forEach { t ->
                    val fontInfo = customFonts.find { it.name == t.fontName }
                    val tf = TypefaceManager.getTypeface(context, t.fontName, fontInfo?.fileName)
                    drawContext.canvas.nativeCanvas.apply {
                        save()
                        translate(t.x, t.y)
                        val textPaint = android.text.TextPaint().apply {
                            color = t.colorArgb
                            textSize = t.fontSize
                            typeface = tf
                            isAntiAlias = true
                            alpha = 128
                        }
                        val width = t.maxWidth.toInt().coerceAtLeast(1)
                        val layout = android.text.StaticLayout.Builder
                            .obtain(t.text, 0, t.text.length, textPaint, width)
                            .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
                            .build()
                        layout.draw(this)
                        restore()
                    }
                }
                selectedImagePainters.forEach { (img, painter) ->
                    translate(left = img.x, top = img.y) {
                        with(painter) { draw(size = Size(img.width, img.height), alpha = 0.5f) }
                    }
                }
                val b = getSelectionBounds(updatedSelectedStrokes, updatedSelectedTexts, updatedSelectedImages)
                if (b.width > 0f) {
                    val pad = 20f
                    val l = b.left - pad
                    val t = b.top - pad
                    val r = b.right + pad
                    val bot = b.bottom + pad
                    val safeScale = if (effectiveScale != 0f) effectiveScale else 1f
                    val safeZoom = if (cameraZoom != 0f) cameraZoom else 1f
                    val ds = 10f / safeScale
                    drawRect(
                        color = Color(0xFF2196F3),
                        topLeft = Offset(l, t),
                        size = Size(r - l, bot - t),
                        style = Stroke(width = 3f / safeZoom, pathEffect = PathEffect.dashPathEffect(floatArrayOf(ds, ds))),
                        alpha = 0.7f
                    )
                    val hc = Color(0xFF2196F3)
                    listOf(Offset(l, t), Offset(r, t), Offset(l, bot), Offset(r, bot)).forEach { c ->
                        drawCircle(color = hc, radius = 25f / safeZoom, center = c)
                        drawCircle(color = Color.White, radius = 12f / safeZoom, center = c)
                    }
                }
            }

            currentPath?.let { path ->
                if (updatedTool == DrawingTool.SELECTION) {
                    val safeScale = if (effectiveScale != 0f) effectiveScale else 1f
                    val safeZoom = if (cameraZoom != 0f) cameraZoom else 1f
                    val ds = 10f / safeScale
                    if (updatedSelectionMode == 0) {
                        drawPath(
                            path,
                            color = Color.Gray,
                            style = Stroke(width = 3f / safeZoom, pathEffect = PathEffect.dashPathEffect(floatArrayOf(ds, ds)))
                        )
                    } else if (currentPoints.isNotEmpty()) {
                        val f = currentPoints.first()
                        val l = currentPoints.last()
                        drawRect(
                            color = Color.Gray,
                            topLeft = Offset(minOf(f.x, l.x), minOf(f.y, l.y)),
                            size = Size(abs(l.x - f.x), abs(l.y - f.y)),
                            style = Stroke(width = 3f / safeZoom, pathEffect = PathEffect.dashPathEffect(floatArrayOf(ds, ds)))
                        )
                    }
                }
            }
        }

        val ePos = if (currentPath != null && currentIsEraser) {
            currentPoints.lastOrNull()?.let { Offset(it.x * effectiveScale + cameraPan.x, it.y * effectiveScale + cameraPan.y) }
        } else {
            null
        }
        if (ePos != null && (currentIsEraser || updatedTool == DrawingTool.ERASER)) {
            val sFact = (size.width / virtualWidth) * (if (isInfiniteCanvas) cameraZoom else 1f)
            val eRad = (updatedStrokeWidth / 2f) * sFact
            drawCircle(color = Color.Black.copy(alpha = 0.2f), radius = eRad, center = ePos, style = Fill)
        }
    }
}
