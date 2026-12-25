package com.midknight.pixelnotes.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.ZipSecurity
import com.midknight.pixelnotes.ui.screens.PdfPageBackground
import java.io.File

private const val A4_VIRTUAL_WIDTH = 1080f
private const val A4_VIRTUAL_HEIGHT = 1527f

@Composable
fun PageThumbnailPreview(
    page: PageEntity,
    modifier: Modifier = Modifier,
    renderBackgroundImage: Boolean = true
) {
    val context = LocalContext.current
    val baseBg = if (page.canvasColor == -1) Color.White else Color(page.canvasColor)

    BoxWithConstraints(
        modifier = modifier
            .background(baseBg)
            .clipToBounds()
    ) {
        val thumbW = maxWidth
        val thumbH = maxHeight

        if (renderBackgroundImage && page.backgroundUri != null) {
            val uriStr = page.backgroundUri
            if (uriStr.contains("?pdfPage=")) {
                val parts = uriStr.split("?pdfPage=")
                val pageIdx = parts.getOrNull(1)?.toIntOrNull() ?: 0
                PdfPageBackground(pdfPath = parts[0], pageIndex = pageIdx)
            } else {
                val resolvedBg = if (uriStr.startsWith("internal://")) {
                    val fileName = ZipSecurity.sanitizeFileName(uriStr.removePrefix("internal://"), "bg.jpg")
                    File(context.filesDir, "inserted_images/$fileName").absolutePath
                } else {
                    uriStr
                }
                AsyncImage(
                    model = resolvedBg,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (page.paperStyle != 0) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val spacing = (size.width / 10f).coerceAtLeast(4f)
                val lineColor = Color.LightGray.copy(alpha = 0.55f)
                when (page.paperStyle) {
                    1 -> {
                        var y = spacing
                        while (y < size.height) {
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 0.7f)
                            y += spacing
                        }
                    }
                    2 -> {
                        var x = spacing
                        while (x < size.width) {
                            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 0.6f)
                            x += spacing
                        }
                        var y = spacing
                        while (y < size.height) {
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 0.6f)
                            y += spacing
                        }
                    }
                    3 -> {
                        var y = spacing
                        while (y < size.height) {
                            var x = spacing
                            while (x < size.width) {
                                drawCircle(lineColor, 0.9f, Offset(x, y))
                                x += spacing
                            }
                            y += spacing
                        }
                    }
                }
            }
        }

        if (renderBackgroundImage && page.imageData.isNotEmpty()) {
            page.imageData.forEach { img ->
                val resolved = remember(img.uri) {
                    if (img.uri.startsWith("internal://")) {
                        val fileName = ZipSecurity.sanitizeFileName(img.uri.removePrefix("internal://"), "image.jpg")
                        File(context.filesDir, "inserted_images/$fileName").absolutePath
                    } else if (img.uri.contains("inserted_images/")) {
                        val fileName = ZipSecurity.sanitizeFileName(img.uri.substringAfterLast("/"), "image.jpg")
                        File(context.filesDir, "inserted_images/$fileName").absolutePath
                    } else {
                        img.uri
                    }
                }
                val xDp = thumbW * (img.x / A4_VIRTUAL_WIDTH)
                val yDp = thumbH * (img.y / A4_VIRTUAL_HEIGHT)
                val wDp = (thumbW * (img.width / A4_VIRTUAL_WIDTH)).coerceAtLeast(4.dp)
                val hDp = (thumbH * (img.height / A4_VIRTUAL_HEIGHT)).coerceAtLeast(4.dp)
                AsyncImage(
                    model = resolved,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .offset(x = xDp, y = yDp)
                        .width(wDp)
                        .height(hDp)
                )
            }
        }

        if (page.textData.isNotEmpty()) {
            page.textData.forEach { textItem ->
                val xDp = thumbW * (textItem.x / A4_VIRTUAL_WIDTH)
                val yDp = thumbH * (textItem.y / A4_VIRTUAL_HEIGHT)
                val wDp = (thumbW * ((textItem.maxWidth * 0.65f) / A4_VIRTUAL_WIDTH)).coerceIn(8.dp, thumbW)
                val hDp = (thumbH * (textItem.fontSize / A4_VIRTUAL_HEIGHT)).coerceIn(2.dp, 8.dp)
                Box(
                    modifier = Modifier
                        .offset(x = xDp, y = yDp)
                        .width(wDp)
                        .height(hDp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(textItem.colorArgb).copy(alpha = 0.6f))
                )
            }
        }

        if (page.drawingData.isNotEmpty()) {
            val needsSaveLayer = remember(page.drawingData) {
                page.drawingData.any { it.isEraser || it.isHighlighter }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val scaleFactor = size.width / A4_VIRTUAL_WIDTH
                if (scaleFactor <= 0f) return@Canvas
                withTransform({
                    scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
                }) {
                    val drawStrokesBlock: () -> Unit = {
                        page.drawingData.forEach { stroke ->
                            val color = if (stroke.isEraser) {
                                Color.Transparent
                            } else {
                                Color(stroke.colorArgb).copy(alpha = if (stroke.isHighlighter) 0.4f else 1f)
                            }
                            val blend = when {
                                stroke.isEraser -> BlendMode.Clear
                                stroke.isHighlighter -> BlendMode.Multiply
                                else -> BlendMode.SrcOver
                            }
                            val strokeW = maxOf(stroke.strokeWidth, 2f / scaleFactor * 0.7f)
                            if (stroke.isEraser || stroke.shapeType != 0 || stroke.isHighlighter) {
                                drawPath(
                                    path = stroke.toPath(),
                                    color = color,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                    blendMode = blend
                                )
                            } else {
                                drawPath(
                                    path = stroke.toPressurePath(),
                                    color = color,
                                    style = Fill,
                                    blendMode = blend
                                )
                            }
                        }
                    }
                    if (needsSaveLayer) {
                        val native = drawContext.canvas.nativeCanvas
                        val layerCount = native.saveLayer(null, null)
                        drawStrokesBlock()
                        native.restoreToCount(layerCount)
                    } else {
                        drawStrokesBlock()
                    }
                }
            }
        }
    }
}
