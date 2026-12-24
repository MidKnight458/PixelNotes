package com.midknight.pixelnotes.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import java.io.File

object PdfBitmapCache {
    private val maxCacheKb: Int = (Runtime.getRuntime().maxMemory() / 1024L / 8L)
        .toInt()
        .coerceAtLeast(8 * 1024)

    private val cache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    fun getOrRender(pdfPath: String, pageIndex: Int, maxHeightPx: Int = 1600): Bitmap? {
        val cacheKey = "$pdfPath#$pageIndex#$maxHeightPx"
        val cached = cache.get(cacheKey)
        if (cached != null && !cached.isRecycled) {
            return cached
        }
        return try {
            val file = File(pdfPath)
            if (!file.exists() || !file.isFile) return null
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = maxHeightPx.toFloat() / page.height.coerceAtLeast(1).toFloat()
                        val targetWidth = (page.width * scale).toInt().coerceAtLeast(1)
                        val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        cache.put(cacheKey, bitmap)
                        bitmap
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun clear() {
        cache.evictAll()
    }
}
