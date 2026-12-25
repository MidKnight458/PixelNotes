package com.midknight.pixelnotes.features.appearance

const val PAYPAL_SUPPORT_URL = "https://www.paypal.com/qrcodes/p2pqrc/3FGSKN683SWL8"

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppColorPalette(
    val key: String,
    val label: String,
    val swatchColorArgb: Long
) {
    COBALT_BLUE("cobalt_blue", "Cobalt Blue", 0xFF1A73E8),
    INDIGO("indigo", "Indigo", 0xFF4A4AD8),
    VIOLET("violet", "Violet", 0xFF7B3CE0),
    CRIMSON_ROSE("crimson_rose", "Crimson Rose", 0xFFC81D4E),
    TERRACOTTA("terracotta", "Terracotta", 0xFFD4520F),
    AMBER_GOLD("amber_gold", "Amber Gold", 0xFFC67608),
    EMERALD("emerald", "Emerald", 0xFF0E8854),
    OCEAN_TEAL("ocean_teal", "Ocean Teal", 0xFF0D8276);

    companion object {
        fun fromKey(key: String?): AppColorPalette =
            entries.firstOrNull { it.key == key } ?: COBALT_BLUE
    }
}

enum class NotesViewMode(val key: String, val label: String) {
    GRID("grid", "Grid"),
    COMPACT_GRID("compact_grid", "Small grid"),
    LIST("list", "List"),
    COMPACT_LIST("compact_list", "Compact list");

    companion object {
        fun fromKey(key: String?): NotesViewMode =
            entries.firstOrNull { it.key == key } ?: GRID
    }
}

data class AppAppearanceState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val followSystemColors: Boolean = true,
    val pitchBlackAmoled: Boolean = false,
    val colorPalette: AppColorPalette = AppColorPalette.COBALT_BLUE,
    val showSupporterBadge: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val notesViewMode: NotesViewMode = NotesViewMode.GRID
) {
    fun settingsSummary(supportsDynamicColor: Boolean): String {
        val parts = mutableListOf(themeMode.label)
        if (pitchBlackAmoled && themeMode != ThemeMode.LIGHT) {
            parts.add("Pitch black")
        }
        val colorLabel = if (followSystemColors && supportsDynamicColor) {
            "System colors"
        } else {
            colorPalette.label
        }
        parts.add(colorLabel)
        return parts.joinToString(" · ")
    }
}
