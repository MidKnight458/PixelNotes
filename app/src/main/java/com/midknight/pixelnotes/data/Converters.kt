package com.midknight.pixelnotes.data

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.domain.ImageData
import com.midknight.pixelnotes.domain.StrokeData
import com.midknight.pixelnotes.domain.TextData

class Converters {
    companion object {
        private val gson = Gson()
        private val strokeListType = object : TypeToken<List<StrokeData>>() {}.type
        private val textListType = object : TypeToken<List<TextData>>() {}.type
        private val imageListType = object : TypeToken<List<ImageData>>() {}.type
        private val audioListType = object : TypeToken<List<AudioData>>() {}.type
    }

    @TypeConverter
    fun fromStrokeList(value: List<StrokeData>): String = gson.toJson(value)

    @TypeConverter
    fun toStrokeList(value: String): List<StrokeData> {
        return gson.fromJson(value, strokeListType) ?: emptyList()
    }

    @TypeConverter
    fun fromTextList(value: List<TextData>): String = gson.toJson(value)

    @TypeConverter
    fun toTextList(value: String): List<TextData> {
        return gson.fromJson(value, textListType) ?: emptyList()
    }

    @TypeConverter
    fun fromImageList(value: List<ImageData>): String = gson.toJson(value)

    @TypeConverter
    fun toImageList(value: String): List<ImageData> {
        return gson.fromJson(value, imageListType) ?: emptyList()
    }

    @TypeConverter
    fun fromAudioList(value: List<AudioData>): String = gson.toJson(value)

    @TypeConverter
    fun toAudioList(value: String): List<AudioData> {
        return gson.fromJson(value, audioListType) ?: emptyList()
    }
}