package com.midknight.pixelnotes.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import coil.compose.rememberAsyncImagePainter
import com.midknight.pixelnotes.data.CustomFont
import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.domain.ImageData
import com.midknight.pixelnotes.domain.LivePressureStrokeBuilder
import com.midknight.pixelnotes.domain.PointData
import com.midknight.pixelnotes.domain.SelectionCorner
import com.midknight.pixelnotes.domain.StrokeData
import com.midknight.pixelnotes.domain.TextData
import com.midknight.pixelnotes.domain.TypefaceManager
import com.midknight.pixelnotes.domain.ZipSecurity
import com.midknight.pixelnotes.domain.computeInfinitePinchTransform
import com.midknight.pixelnotes.domain.detectAndSnapShape
import com.midknight.pixelnotes.domain.findIntersectingStrokes
import com.midknight.pixelnotes.domain.hitTestSelectionCorner
import com.midknight.pixelnotes.domain.isInsideSelectionBox
import com.midknight.pixelnotes.domain.isMultiTouchCooldownActive
import com.midknight.pixelnotes.domain.isPalmRejectedByStylus
import com.midknight.pixelnotes.domain.smoothStylusPressure
import com.midknight.pixelnotes.ui.viewmodels.DrawingTool
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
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

private data class CachedTextLayout(
    val textData: TextData,
    val layout: android.text.StaticLayout
)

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
    modifier: Modifier = Modifier,
    currentEraserWidth: Float = currentStrokeWidth,
    isMultiTouchActive: Boolean = false,
    lastMultiTouchEndTimeMs: Long = 0L,
    onStylusActivity: (Boolean) -> Unit = {},
    onMultiTouchStateChange: (Boolean) -> Unit = {},
    audios: List<AudioData> = emptyList(),
    focusedAudioHighlightId: String? = null,
    isPinPlacementMode: Boolean = false,
    onAudioPinPlace: (Float, Float) -> Unit = { _, _ -> },
    onAudioPinTap: (AudioData) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }

    var currentPath by remember { mutableStateOf<Path?>(null) }
    var currentPoints by remember { mutableStateOf(mutableListOf<PointData>()) }
    val livePressureBuilder = remember { LivePressureStrokeBuilder(currentStrokeWidth) }
    var activePressureBuilder by remember { mutableStateOf<LivePressureStrokeBuilder?>(null) }
    var liveEraserPath by remember { mutableStateOf<Path?>(null) }
    var pendingErasedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var lastTapTime by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var overlayTrigger by remember { mutableIntStateOf(0) }
    var eraserLayerTrigger by remember { mutableIntStateOf(0) }
    var currentIsEraser by remember { mutableStateOf(false) }
    var currentIsSnappedShape by remember { mutableStateOf(false) }
    var activeStrokeWidth by remember { mutableStateOf(currentStrokeWidth) }
    var activeEraserVirtualPos by remember { mutableStateOf<Offset?>(null) }
    var hoverTipVirtualPos by remember { mutableStateOf<Offset?>(null) }
    var hoverIsEraser by remember { mutableStateOf(false) }
    var processedResetTrigger by remember { mutableIntStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var lastStylusSeenMs by remember { mutableLongStateOf(0L) }
    var localMultiTouchEndMs by remember { mutableLongStateOf(0L) }

    val updatedColor by rememberUpdatedState(currentColor)
    val updatedStrokeWidth by rememberUpdatedState(currentStrokeWidth)
    val updatedEraserWidth by rememberUpdatedState(currentEraserWidth)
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
    val updatedIsMultiTouchActive by rememberUpdatedState(isMultiTouchActive)
    val updatedLastMultiTouchEndMs by rememberUpdatedState(lastMultiTouchEndTimeMs)
    val updatedOnStylusActivity by rememberUpdatedState(onStylusActivity)
    val updatedOnMultiTouchStateChange by rememberUpdatedState(onMultiTouchStateChange)
    val updatedImages by rememberUpdatedState(images)
    val updatedAudios by rememberUpdatedState(audios)
    val updatedIsPinPlacementMode by rememberUpdatedState(isPinPlacementMode)
    val updatedOnAudioPinPlace by rememberUpdatedState(onAudioPinPlace)
    val updatedOnAudioPinTap by rememberUpdatedState(onAudioPinTap)

    val virtualWidth = 1080f

    LaunchedEffect(cameraResetTrigger, canvasSize) {
        if (cameraResetTrigger > processedResetTrigger && canvasSize.width > 0 && canvasSize.height > 0) {
            processedResetTrigger = cameraResetTrigger
            if (isInfiniteCanvas) {
                val b = getSelectionBounds(updatedStrokes, updatedTexts, updatedImages)
                if (b.width > 0f) {
                    val pad = 400f
                    val targetW = b.width + pad * 2
                    val targetH = b.height + pad * 2
                    val desiredEffectiveScale = minOf(canvasSize.width / targetW, canvasSize.height / targetH)
                    val newZoom = (desiredEffectiveScale / (canvasSize.width / virtualWidth)).coerceIn(0.1f, 50f)
                    val newScale = (canvasSize.width / virtualWidth) * newZoom
                    val newPan = Offset(
                        canvasSize.width / 2f - b.center.x * newScale,
                        canvasSize.height / 2f - b.center.y * newScale
                    )
                    onCameraChange(newPan, newZoom)
                } else {
                    onCameraChange(Offset.Zero, 1f)
                }
            } else {
                onCameraChange(Offset.Zero, 1f)
            }
        }
    }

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

    val cachedTextLayouts = remember(texts, customFonts) {
        texts.map { t ->
            val fontInfo = customFonts.find { it.name == t.fontName }
            val tf = TypefaceManager.getTypeface(context, t.fontName, fontInfo?.fileName)
            val paint = android.text.TextPaint().apply {
                color = t.colorArgb
                textSize = t.fontSize
                typeface = tf
                isAntiAlias = true
            }
            val width = t.maxWidth.toInt().coerceAtLeast(1)
            val layout = android.text.StaticLayout.Builder
                .obtain(t.text, 0, t.text.length, paint, width)
                .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
                .build()
            CachedTextLayout(t, layout)
        }
    }

    val cachedSelectedTextLayouts = remember(selectedTexts, customFonts) {
        selectedTexts.map { t ->
            val fontInfo = customFonts.find { it.name == t.fontName }
            val tf = TypefaceManager.getTypeface(context, t.fontName, fontInfo?.fileName)
            val paint = android.text.TextPaint().apply {
                color = t.colorArgb
                textSize = t.fontSize
                typeface = tf
                isAntiAlias = true
                alpha = 128
            }
            val width = t.maxWidth.toInt().coerceAtLeast(1)
            val layout = android.text.StaticLayout.Builder
                .obtain(t.text, 0, t.text.length, paint, width)
                .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
                .build()
            CachedTextLayout(t, layout)
        }
    }

    val hasEraserOrHighlighterInCommitted = remember(strokes) {
        strokes.any { it.isEraser || it.isHighlighter }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(isInfiniteCanvas) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val now = System.currentTimeMillis()
                        val toVirtual: (Offset) -> PointData = { p ->
                            val activeZoom = if (isInfiniteCanvas) updatedCameraZoom else 1f
                            val activePan = if (isInfiniteCanvas) updatedCameraPan else Offset.Zero
                            val currentEffectiveScale = (size.width / virtualWidth) * activeZoom
                            val sVal = if (currentEffectiveScale != 0f) currentEffectiveScale else 1f
                            PointData((p.x - activePan.x) / sVal, (p.y - activePan.y) / sVal)
                        }

                        val anyStylusEvent = event.changes.firstOrNull {
                            it.type == PointerType.Stylus || it.type == PointerType.Eraser
                        }
                        if (anyStylusEvent != null) {
                            lastStylusSeenMs = now
                            updatedOnStylusActivity(true)
                            if (event.type == PointerEventType.Exit) {
                                hoverTipVirtualPos = null
                                overlayTrigger++
                                continue
                            } else if (!anyStylusEvent.pressed) {
                                val hv = toVirtual(anyStylusEvent.position)
                                hoverTipVirtualPos = Offset(hv.x, hv.y)
                                hoverIsEraser = anyStylusEvent.type == PointerType.Eraser || updatedTool == DrawingTool.ERASER
                                overlayTrigger++
                                continue
                            } else {
                                hoverTipVirtualPos = null
                            }
                        } else if (event.type == PointerEventType.Exit) {
                            hoverTipVirtualPos = null
                            overlayTrigger++
                            continue
                        }

                        val touches = event.changes.filter { it.pressed }
                        if (touches.isEmpty()) continue

                        if (updatedIsPinPlacementMode && touches.size == 1) {
                            val pinPointer = touches.first()
                            val v = toVirtual(pinPointer.position)
                            pinPointer.consume()
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val ch = ev.changes.find { it.id == pinPointer.id }
                                if (ch == null || !ch.pressed) break
                                ch.consume()
                            }
                            haptic.heavyClick()
                            updatedOnAudioPinPlace(v.x, v.y)
                            continue
                        }

                        val stylusChange = touches.find {
                            it.type == PointerType.Stylus ||
                                it.type == PointerType.Eraser ||
                                it.type == PointerType.Mouse
                        }

                        val effectiveMultiTouchEndMs = maxOf(updatedLastMultiTouchEndMs, localMultiTouchEndMs)
                        val activePointer = stylusChange ?: if (
                            updatedFingerDrawingEnabled &&
                            touches.size == 1 &&
                            !updatedIsMultiTouchActive &&
                            !isMultiTouchCooldownActive(now, effectiveMultiTouchEndMs) &&
                            !isPalmRejectedByStylus(now, lastStylusSeenMs)
                        ) {
                            touches.first()
                        } else {
                            null
                        }

                        if (activePointer != null) {
                            val isStylusOrPointer = stylusChange != null
                            val pass = if (isStylusOrPointer) PointerEventPass.Initial else PointerEventPass.Main
                            val primaryId = activePointer.id

                            val tapV = toVirtual(activePointer.position)
                            val hitPin = updatedAudios.firstOrNull { audio ->
                                hypot(tapV.x - audio.x, tapV.y - audio.y) <= 44f
                            }
                            if (hitPin != null && !updatedIsPinPlacementMode && updatedTool != DrawingTool.ERASER) {
                                activePointer.consume()
                                var moved = false
                                val downPos = activePointer.position
                                while (true) {
                                    val ev = awaitPointerEvent(pass)
                                    val ch = ev.changes.find { it.id == primaryId }
                                    if (ch == null || !ch.pressed) break
                                    if (hypot(ch.position.x - downPos.x, ch.position.y - downPos.y) > 20f) {
                                        moved = true
                                    }
                                    ch.consume()
                                }
                                if (!moved) {
                                    haptic.click()
                                    updatedOnAudioPinTap(hitPin)
                                    continue
                                }
                            }

                            val isBarrelSelect = isStylusOrPointer &&
                                (event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed)
                            val isTailEraser = activePointer.type == PointerType.Eraser
                            val effectiveTool = when {
                                isBarrelSelect -> DrawingTool.SELECTION
                                isTailEraser -> DrawingTool.ERASER
                                else -> updatedTool
                            }

                            val isTouchOnlyBlocked = !isStylusOrPointer &&
                                (event.changes.count { it.pressed } > 1 || updatedIsMultiTouchActive)
                            if (isTouchOnlyBlocked) continue

                            if (effectiveTool == DrawingTool.TEXT || effectiveTool == DrawingTool.SELECTION) {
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
                            }

                            if (effectiveTool == DrawingTool.TEXT) {
                                val downPos = activePointer.position
                                var maxDrag = 0f
                                var aborted = false
                                activePointer.consume()
                                while (true) {
                                    val evLoop = awaitPointerEvent(pass)
                                    if (!isStylusOrPointer && (evLoop.changes.count { it.pressed } > 1 || updatedIsMultiTouchActive)) {
                                        aborted = true
                                        break
                                    }
                                    val change = evLoop.changes.find { it.id == primaryId }
                                    if (change == null || !change.pressed) break
                                    val dist = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                                    if (dist > maxDrag) maxDrag = dist
                                    change.consume()
                                }
                                if (!aborted && maxDrag < 24f) {
                                    val v = toVirtual(downPos)
                                    onTextToolTap(v.x, v.y)
                                }
                                continue
                            }

                            if (effectiveTool == DrawingTool.SELECTION) {
                                val tv = toVirtual(activePointer.position)
                                val touchX = tv.x
                                val touchY = tv.y
                                val bounds = getSelectionBounds(updatedSelectedStrokes, updatedSelectedTexts, updatedSelectedImages)

                                if (updatedIsSelectionActive && bounds.width > 0f) {
                                    val pad = 20f
                                    val safeZoom = if (isInfiniteCanvas && updatedCameraZoom != 0f) updatedCameraZoom else 1f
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
                                            if (!isStylusOrPointer && (evLoop.changes.count { it.pressed } > 1 || updatedIsMultiTouchActive)) break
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
                                            if (!isStylusOrPointer && (actualEv.changes.count { it.pressed } > 1 || updatedIsMultiTouchActive)) break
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
                                currentIsSnappedShape = false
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
                                    if (!isStylusOrPointer && (actualEv.changes.count { it.pressed } > 1 || updatedIsMultiTouchActive)) {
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
                                        overlayTrigger++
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
                                overlayTrigger++
                                continue
                            }

                            currentIsEraser = effectiveTool == DrawingTool.ERASER || isTailEraser
                            activeStrokeWidth = if (currentIsEraser) updatedEraserWidth else updatedStrokeWidth
                            val sv = toVirtual(activePointer.position)

                            if (currentIsEraser && updatedEraserType == 1) {
                                val strokesToRemove = mutableSetOf<StrokeData>()
                                val erasedIds = mutableSetOf<String>()
                                var abortedForMultiTouch = false
                                activeEraserVirtualPos = Offset(sv.x, sv.y)
                                activePointer.consume()
                                val initialHits = findIntersectingStrokes(
                                    strokes = updatedStrokes,
                                    pointX = sv.x,
                                    pointY = sv.y,
                                    eraserRadius = activeStrokeWidth / 2f
                                )
                                if (initialHits.isNotEmpty()) {
                                    strokesToRemove.addAll(initialHits)
                                    initialHits.forEach { erasedIds.add(it.id) }
                                    pendingErasedIds = erasedIds.toSet()
                                    eraserLayerTrigger++
                                }
                                overlayTrigger++
                                while (true) {
                                    val evLoop = awaitPointerEvent(pass)
                                    val stylusAppeared = !isStylusOrPointer && evLoop.changes.any {
                                        it.pressed && (it.type == PointerType.Stylus || it.type == PointerType.Eraser)
                                    }
                                    if (!isStylusOrPointer && (evLoop.changes.count { it.pressed } > 1 || updatedIsMultiTouchActive || stylusAppeared)) {
                                        abortedForMultiTouch = true
                                        break
                                    }
                                    val change = evLoop.changes.find { it.id == primaryId }
                                    if (isStylusOrPointer) {
                                        evLoop.changes.forEach { if (it.id != primaryId) it.consume() }
                                        if (change != null) lastStylusSeenMs = System.currentTimeMillis()
                                    }
                                    if (change == null || !change.pressed) break
                                    var newlyHit = false
                                    change.historical.forEach { h ->
                                        val hv = toVirtual(h.position)
                                        val hHits = findIntersectingStrokes(
                                            strokes = updatedStrokes,
                                            pointX = hv.x,
                                            pointY = hv.y,
                                            eraserRadius = activeStrokeWidth / 2f
                                        )
                                        hHits.forEach { hit ->
                                            if (strokesToRemove.add(hit)) {
                                                erasedIds.add(hit.id)
                                                newlyHit = true
                                            }
                                        }
                                    }
                                    val cv = toVirtual(change.position)
                                    activeEraserVirtualPos = Offset(cv.x, cv.y)
                                    val hits = findIntersectingStrokes(
                                        strokes = updatedStrokes,
                                        pointX = cv.x,
                                        pointY = cv.y,
                                        eraserRadius = activeStrokeWidth / 2f
                                    )
                                    hits.forEach { hit ->
                                        if (strokesToRemove.add(hit)) {
                                            erasedIds.add(hit.id)
                                            newlyHit = true
                                        }
                                    }
                                    if (newlyHit) {
                                        pendingErasedIds = erasedIds.toSet()
                                        eraserLayerTrigger++
                                    }
                                    overlayTrigger++
                                    change.consume()
                                }
                                activeEraserVirtualPos = null
                                pendingErasedIds = emptySet()
                                eraserLayerTrigger++
                                overlayTrigger++
                                if (!abortedForMultiTouch && strokesToRemove.isNotEmpty()) {
                                    haptic.tick()
                                    onStrokesRemove(strokesToRemove.toList())
                                }
                                if (isStylusOrPointer) updatedOnStylusActivity(false)
                            } else {
                                var smoothedPressure = if (isStylusOrPointer) {
                                    if (activePointer.pressure > 0f) activePointer.pressure else 0.5f
                                } else {
                                    1f
                                }
                                val path = Path().apply { moveTo(sv.x, sv.y) }
                                val startPoint = PointData(sv.x, sv.y, smoothedPressure)
                                val points = mutableListOf(startPoint)
                                var prevX = sv.x
                                var prevY = sv.y
                                var anchorX = sv.x
                                var anchorY = sv.y
                                var lastSignificantMoveMs = System.currentTimeMillis()
                                val usePressureLive = !currentIsEraser && effectiveTool == DrawingTool.PEN
                                val builder = if (usePressureLive) {
                                    LivePressureStrokeBuilder(activeStrokeWidth).also { it.reset(startPoint) }
                                } else {
                                    null
                                }
                                currentPath = path
                                activePressureBuilder = builder
                                liveEraserPath = if (currentIsEraser) path else null
                                currentPoints = points
                                currentIsSnappedShape = false
                                if (currentIsEraser) {
                                    activeEraserVirtualPos = Offset(sv.x, sv.y)
                                    eraserLayerTrigger++
                                }
                                overlayTrigger++
                                activePointer.consume()
                                var isHoldingShape = false
                                var isZooming = false

                                val trySnapShape = {
                                    if (!currentIsEraser && !isHoldingShape && points.size > 15) {
                                        val snap = detectAndSnapShape(points)
                                        if (snap != null) {
                                            haptic.heavyClick()
                                            isHoldingShape = true
                                            currentIsSnappedShape = true
                                            activePressureBuilder = null
                                            points.clear()
                                            points.addAll(snap)
                                            path.reset()
                                            path.moveTo(points.first().x, points.first().y)
                                            for (i in 1 until points.size) {
                                                path.lineTo(points[i].x, points[i].y)
                                            }
                                            overlayTrigger++
                                        }
                                    }
                                }

                                while (true) {
                                    val evLoop = withTimeoutOrNull(450) { awaitPointerEvent(pass) }
                                    if (evLoop == null) {
                                        trySnapShape()
                                        continue
                                    }
                                    val stylusAppeared = !isStylusOrPointer && evLoop.changes.any {
                                        it.pressed && (it.type == PointerType.Stylus || it.type == PointerType.Eraser)
                                    }
                                    if (!isStylusOrPointer && (evLoop.changes.count { it.pressed } > 1 || updatedIsMultiTouchActive || stylusAppeared)) {
                                        isZooming = true
                                        break
                                    }
                                    val change = evLoop.changes.find { it.id == primaryId }
                                    if (isStylusOrPointer) {
                                        evLoop.changes.forEach { if (it.id != primaryId) it.consume() }
                                        if (change != null) lastStylusSeenMs = System.currentTimeMillis()
                                    }
                                    if (change == null || !change.pressed) break
                                    val loopNow = System.currentTimeMillis()
                                    if (!isHoldingShape) {
                                        change.historical.forEach { h ->
                                            val hv = toVirtual(h.position)
                                            if (hypot(hv.x - prevX, hv.y - prevY) >= 0.5f) {
                                                val hPressure = if (isStylusOrPointer) {
                                                    smoothedPressure = smoothStylusPressure(smoothedPressure, change.pressure)
                                                    smoothedPressure
                                                } else {
                                                    1f
                                                }
                                                val pt = PointData(hv.x, hv.y, hPressure)
                                                points.add(pt)
                                                val midX = (prevX + hv.x) / 2f
                                                val midY = (prevY + hv.y) / 2f
                                                path.quadraticTo(prevX, prevY, midX, midY)
                                                builder?.append(pt)
                                                prevX = hv.x
                                                prevY = hv.y
                                                if (hypot(hv.x - anchorX, hv.y - anchorY) > 3.5f) {
                                                    anchorX = hv.x
                                                    anchorY = hv.y
                                                    lastSignificantMoveMs = loopNow
                                                }
                                            }
                                        }
                                        val cv = toVirtual(change.position)
                                        if (hypot(cv.x - prevX, cv.y - prevY) >= 0.5f) {
                                            val cPressure = if (isStylusOrPointer) {
                                                smoothedPressure = smoothStylusPressure(smoothedPressure, change.pressure)
                                                smoothedPressure
                                            } else {
                                                1f
                                            }
                                            val pt = PointData(cv.x, cv.y, cPressure)
                                            points.add(pt)
                                            val midX = (prevX + cv.x) / 2f
                                            val midY = (prevY + cv.y) / 2f
                                            path.quadraticTo(prevX, prevY, midX, midY)
                                            builder?.append(pt)
                                            prevX = cv.x
                                            prevY = cv.y
                                            if (hypot(cv.x - anchorX, cv.y - anchorY) > 3.5f) {
                                                anchorX = cv.x
                                                anchorY = cv.y
                                                lastSignificantMoveMs = loopNow
                                            }
                                            if (currentIsEraser) {
                                                activeEraserVirtualPos = Offset(cv.x, cv.y)
                                                eraserLayerTrigger++
                                            }
                                            overlayTrigger++
                                        } else if (loopNow - lastSignificantMoveMs >= 450L) {
                                            trySnapShape()
                                        }
                                    }
                                    change.consume()
                                }
                                activeEraserVirtualPos = null
                                liveEraserPath = null
                                activePressureBuilder = null
                                livePressureBuilder.clear()
                                if (!isZooming) {
                                    if (!isHoldingShape) {
                                        if (points.size == 1) {
                                            path.lineTo(prevX + 0.01f, prevY)
                                        } else {
                                            path.lineTo(prevX, prevY)
                                        }
                                    }
                                    haptic.tick()
                                    onStrokeAdd(
                                        StrokeData(
                                            points = points.toList(),
                                            colorArgb = updatedColor.toArgb(),
                                            strokeWidth = activeStrokeWidth,
                                            isEraser = currentIsEraser,
                                            isHighlighter = effectiveTool == DrawingTool.HIGHLIGHTER && !currentIsEraser,
                                            shapeType = if (isHoldingShape) 1 else 0
                                        )
                                    )
                                }
                                currentPath = null
                                currentPoints = mutableListOf()
                                currentIsSnappedShape = false
                                eraserLayerTrigger++
                                overlayTrigger++
                                if (isStylusOrPointer) updatedOnStylusActivity(false)
                            }
                        } else if (touches.size > 1 && isInfiniteCanvas) {
                            updatedOnMultiTouchStateChange(true)
                            var prevTouchCount = touches.size
                            var stillPressed = true
                            try {
                                while (stillPressed) {
                                    val evLoop = awaitPointerEvent(PointerEventPass.Initial)
                                    val touchChanges = evLoop.changes.filter { it.pressed && it.type == PointerType.Touch }
                                    val touchCount = touchChanges.size
                                    if (touchCount >= 2 && prevTouchCount >= 2) {
                                        val zoomChange = evLoop.calculateZoom()
                                        val panChange = evLoop.calculatePan()
                                        val centroid = evLoop.calculateCentroid(useCurrent = false)
                                        val (newPan, newZoom) = computeInfinitePinchTransform(
                                            currentZoom = updatedCameraZoom,
                                            currentPan = updatedCameraPan,
                                            zoomChange = zoomChange,
                                            panChange = panChange,
                                            centroid = centroid
                                        )
                                        onCameraChange(newPan, newZoom)
                                        overlayTrigger++
                                    }
                                    evLoop.changes.forEach { it.consume() }
                                    prevTouchCount = touchCount
                                    stillPressed = evLoop.changes.any { it.pressed }
                                }
                            } finally {
                                localMultiTouchEndMs = System.currentTimeMillis()
                                updatedOnMultiTouchStateChange(false)
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            eraserLayerTrigger
            val activeZoom = if (isInfiniteCanvas) cameraZoom else 1f
            val activePan = if (isInfiniteCanvas) cameraPan else Offset.Zero
            val effectiveScale = (size.width / virtualWidth) * activeZoom
            if (effectiveScale <= 0f) return@Canvas

            withTransform({
                translate(activePan.x, activePan.y)
                scale(scaleX = effectiveScale, scaleY = effectiveScale, pivot = Offset.Zero)
            }) {
                if (isInfiniteCanvas) {
                    val gc = Color.LightGray.copy(alpha = 0.35f)
                    val baseStep = 50f
                    val gridStep = when {
                        cameraZoom < 0.25f -> baseStep * 8f
                        cameraZoom < 0.5f -> baseStep * 4f
                        cameraZoom < 0.9f -> baseStep * 2f
                        else -> baseStep
                    }
                    val th = 1.6f / effectiveScale
                    val visLeft = (-activePan.x) / effectiveScale
                    val visTop = (-activePan.y) / effectiveScale
                    val visRight = (size.width - activePan.x) / effectiveScale
                    val visBottom = (size.height - activePan.y) / effectiveScale
                    val startX = floor(visLeft / gridStep) * gridStep
                    val endX = ceil(visRight / gridStep) * gridStep
                    val startY = floor(visTop / gridStep) * gridStep
                    val endY = ceil(visBottom / gridStep) * gridStep

                    var x = startX
                    while (x <= endX) {
                        drawLine(gc, Offset(x, visTop), Offset(x, visBottom), th)
                        x += gridStep
                    }
                    var y = startY
                    while (y <= endY) {
                        drawLine(gc, Offset(visLeft, y), Offset(visRight, y), th)
                        y += gridStep
                    }
                } else {
                    drawRect(color = Color.LightGray, topLeft = Offset.Zero, size = Size(1080f, 1527f), style = Stroke(width = 2f))
                }

                baseImagePainters.forEach { (img, painter) ->
                    translate(left = img.x, top = img.y) {
                        with(painter) { draw(size = Size(img.width, img.height)) }
                    }
                }

                val activeEraserStroke = liveEraserPath
                val needsSaveLayer = hasEraserOrHighlighterInCommitted || activeEraserStroke != null

                val drawCommittedStrokes: () -> Unit = {
                    val hiddenIds = pendingErasedIds
                    strokes.forEach { s ->
                        if (hiddenIds.isNotEmpty() && s.id in hiddenIds) return@forEach
                        val color = if (s.isEraser) {
                            Color.Transparent
                        } else {
                            Color(s.colorArgb).copy(alpha = if (s.isHighlighter) 0.4f else 1f)
                        }
                        val blend = if (s.isEraser) {
                            BlendMode.Clear
                        } else if (s.isHighlighter) {
                            BlendMode.Multiply
                        } else {
                            BlendMode.SrcOver
                        }
                        if (s.isEraser || s.shapeType != 0 || s.isHighlighter) {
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
                    if (activeEraserStroke != null) {
                        drawPath(
                            path = activeEraserStroke,
                            color = Color.Transparent,
                            style = Stroke(width = activeStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            blendMode = BlendMode.Clear
                        )
                    }
                }

                if (needsSaveLayer) {
                    val native = drawContext.canvas.nativeCanvas
                    val layerCount = native.saveLayer(null, null)
                    drawCommittedStrokes()
                    native.restoreToCount(layerCount)
                } else {
                    drawCommittedStrokes()
                }

                cachedTextLayouts.forEach { item ->
                    drawContext.canvas.nativeCanvas.apply {
                        save()
                        translate(item.textData.x, item.textData.y)
                        item.layout.draw(this)
                        restore()
                    }
                }

                if (audios.isNotEmpty()) {
                    val pinColor = Color(0xFF1A73E8)
                    val pinBg = Color.White
                    audios.forEach { audio ->
                        val isFocused = audio.id == focusedAudioHighlightId
                        val pinCenter = Offset(audio.x, audio.y)
                        drawCircle(color = pinBg, radius = if (isFocused) 24f else 19f, center = pinCenter)
                        drawCircle(
                            color = pinColor,
                            radius = if (isFocused) 20f else 15f,
                            center = pinCenter
                        )
                        drawCircle(
                            color = pinBg,
                            radius = 5f,
                            center = Offset(audio.x, audio.y - 2f)
                        )
                        drawLine(
                            color = pinBg,
                            start = Offset(audio.x, audio.y + 3f),
                            end = Offset(audio.x, audio.y + 8f),
                            strokeWidth = 2.6f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            overlayTrigger
            val activeZoom = if (isInfiniteCanvas) cameraZoom else 1f
            val activePan = if (isInfiniteCanvas) cameraPan else Offset.Zero
            val effectiveScale = (size.width / virtualWidth) * activeZoom
            if (effectiveScale <= 0f) return@Canvas

            withTransform({
                translate(activePan.x, activePan.y)
                scale(scaleX = effectiveScale, scaleY = effectiveScale, pivot = Offset.Zero)
            }) {
                if (updatedIsSelectionActive) {
                    updatedSelectedStrokes.forEach { s ->
                        val color = Color(s.colorArgb).copy(alpha = if (s.isHighlighter) 0.4f else 1f)
                        val blend = if (s.isHighlighter) BlendMode.Multiply else BlendMode.SrcOver
                        if (s.shapeType != 0 || s.isHighlighter) {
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

                    cachedSelectedTextLayouts.forEach { item ->
                        drawContext.canvas.nativeCanvas.apply {
                            save()
                            translate(item.textData.x, item.textData.y)
                            item.layout.draw(this)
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
                        val safeZoom = if (isInfiniteCanvas && cameraZoom != 0f) cameraZoom else 1f
                        val ds = 10f / effectiveScale
                        drawRect(
                            color = Color(0xFF1A73E8),
                            topLeft = Offset(l, t),
                            size = Size(r - l, bot - t),
                            style = Stroke(width = 3f / safeZoom, pathEffect = PathEffect.dashPathEffect(floatArrayOf(ds, ds))),
                            alpha = 0.8f
                        )
                        val hc = Color(0xFF1A73E8)
                        listOf(Offset(l, t), Offset(r, t), Offset(l, bot), Offset(r, bot)).forEach { c ->
                            drawCircle(color = hc, radius = 24f / safeZoom, center = c)
                            drawCircle(color = Color.White, radius = 11f / safeZoom, center = c)
                        }
                    }
                }

                val activeAudio = focusedAudioHighlightId?.let { id -> audios.firstOrNull { it.id == id } }
                if (activeAudio != null) {
                    val w = activeAudio.anchorWidth.coerceAtLeast(140f)
                    val h = activeAudio.anchorHeight.coerceAtLeast(140f)
                    val ds = 12f / effectiveScale
                    drawRect(
                        color = Color(0xFF1A73E8).copy(alpha = 0.12f),
                        topLeft = Offset(activeAudio.x - w / 2f, activeAudio.y - h / 2f),
                        size = Size(w, h)
                    )
                    drawRect(
                        color = Color(0xFF1A73E8).copy(alpha = 0.7f),
                        topLeft = Offset(activeAudio.x - w / 2f, activeAudio.y - h / 2f),
                        size = Size(w, h),
                        style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(ds, ds)))
                    )
                }

                val liveBuilder = activePressureBuilder
                if (liveBuilder != null && liveBuilder.isNotEmpty() && !currentIsEraser && updatedTool == DrawingTool.PEN) {
                    drawPath(
                        path = liveBuilder.path,
                        color = updatedColor,
                        style = Fill,
                        blendMode = BlendMode.SrcOver
                    )
                } else {
                    currentPath?.let { path ->
                        if (updatedTool == DrawingTool.SELECTION) {
                            val safeZoom = if (isInfiniteCanvas && cameraZoom != 0f) cameraZoom else 1f
                            val ds = 10f / effectiveScale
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
                        } else if (!currentIsEraser && (updatedTool == DrawingTool.HIGHLIGHTER || currentIsSnappedShape)) {
                            val color = updatedColor.copy(alpha = if (updatedTool == DrawingTool.HIGHLIGHTER) 0.4f else 1f)
                            val blend = if (updatedTool == DrawingTool.HIGHLIGHTER) BlendMode.Multiply else BlendMode.SrcOver
                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(width = activeStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                blendMode = blend
                            )
                        }
                    }
                }
            }

            val ePos = activeEraserVirtualPos?.let {
                Offset(it.x * effectiveScale + activePan.x, it.y * effectiveScale + activePan.y)
            }
            if (ePos != null) {
                val eRad = maxOf(2f, (activeStrokeWidth / 2f) * effectiveScale)
                drawCircle(color = Color.Black.copy(alpha = 0.14f), radius = eRad, center = ePos, style = Fill)
                drawCircle(color = Color.Gray.copy(alpha = 0.8f), radius = eRad, center = ePos, style = Stroke(width = 1.5f))
            }

            val hPos = hoverTipVirtualPos?.let {
                Offset(it.x * effectiveScale + activePan.x, it.y * effectiveScale + activePan.y)
            }
            if (hPos != null && currentPath == null && activeEraserVirtualPos == null) {
                val hoverWidth = if (hoverIsEraser) updatedEraserWidth else updatedStrokeWidth
                val hRad = maxOf(2f, (hoverWidth / 2f) * effectiveScale)
                val hoverColor = if (hoverIsEraser) Color.Gray else updatedColor
                drawCircle(
                    color = hoverColor.copy(alpha = 0.65f),
                    radius = hRad,
                    center = hPos,
                    style = Stroke(width = 1.5f)
                )
            }
        }
    }
}
