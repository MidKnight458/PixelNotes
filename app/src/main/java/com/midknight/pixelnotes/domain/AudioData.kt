package com.midknight.pixelnotes.domain

data class AudioData(
    val id: String,
    val uri: String,
    val x: Float,
    val y: Float,
    val durationMs: Long,
    val title: String = "",
    val createdAt: Long = 0L,
    val anchorWidth: Float = 0f,
    val anchorHeight: Float = 0f,
    val linkedObjectId: String? = null,
    val linkedObjectType: String? = null
) {
    fun displayTitle(fallbackIndex: Int): String {
        val trimmed = title.trim()
        return if (trimmed.isNotEmpty()) trimmed else "Voice note ${fallbackIndex + 1}"
    }
}
