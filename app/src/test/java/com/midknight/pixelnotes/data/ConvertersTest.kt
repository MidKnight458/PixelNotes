package com.midknight.pixelnotes.data

import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.domain.ImageData
import com.midknight.pixelnotes.domain.PointData
import com.midknight.pixelnotes.domain.StrokeData
import com.midknight.pixelnotes.domain.TextData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun roundTripsAllEntityLists() {
        val strokes = listOf(StrokeData(listOf(PointData(1f, 2f, 0.5f)), -16777216, 4f, isHighlighter = true))
        assertEquals(strokes, converters.toStrokeList(converters.fromStrokeList(strokes)))

        val texts = listOf(TextData(id = "t1", x = 10f, y = 20f, text = "Note", colorArgb = -16777216, fontSize = 24f, fontName = "Serif"))
        assertEquals(texts, converters.toTextList(converters.fromTextList(texts)))

        val images = listOf(ImageData(id = "i1", x = 5f, y = 6f, width = 100f, height = 200f, uri = "internal://a.jpg"))
        assertEquals(images, converters.toImageList(converters.fromImageList(images)))

        val audios = listOf(AudioData(id = "a1", uri = "/files/audio.m4a", x = 0f, y = 0f, durationMs = 12_000L))
        assertEquals(audios, converters.toAudioList(converters.fromAudioList(audios)))
    }

    @Test
    fun decodesEmptyJsonLists() {
        assertTrue(converters.toStrokeList("[]").isEmpty())
        assertTrue(converters.toTextList("[]").isEmpty())
        assertTrue(converters.toImageList("[]").isEmpty())
        assertTrue(converters.toAudioList("[]").isEmpty())
    }
}
