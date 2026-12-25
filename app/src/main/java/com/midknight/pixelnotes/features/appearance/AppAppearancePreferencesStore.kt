package com.midknight.pixelnotes.features.appearance

import android.content.Context

interface AppAppearancePreferencesStore {
    fun read(): AppAppearanceState
    fun write(state: AppAppearanceState)
}

class SharedPreferencesAppAppearanceStore(
    context: Context
) : AppAppearancePreferencesStore {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun read(): AppAppearanceState = AppAppearanceState(
        themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.key)),
        followSystemColors = prefs.getBoolean(KEY_FOLLOW_SYSTEM_COLORS, true),
        pitchBlackAmoled = prefs.getBoolean(KEY_PITCH_BLACK_AMOLED, false),
        colorPalette = AppColorPalette.fromKey(
            prefs.getString(KEY_COLOR_PALETTE, AppColorPalette.COBALT_BLUE.key)
        ),
        showSupporterBadge = prefs.getBoolean(KEY_SHOW_SUPPORTER_BADGE, false),
        hasCompletedOnboarding = prefs.getBoolean(KEY_HAS_COMPLETED_ONBOARDING, false),
        notesViewMode = NotesViewMode.fromKey(
            prefs.getString(KEY_NOTES_VIEW_MODE, NotesViewMode.GRID.key)
        )
    )

    override fun write(state: AppAppearanceState) {
        prefs.edit()
            .putString(KEY_THEME_MODE, state.themeMode.key)
            .putBoolean(KEY_FOLLOW_SYSTEM_COLORS, state.followSystemColors)
            .putBoolean(KEY_PITCH_BLACK_AMOLED, state.pitchBlackAmoled)
            .putString(KEY_COLOR_PALETTE, state.colorPalette.key)
            .putBoolean(KEY_SHOW_SUPPORTER_BADGE, state.showSupporterBadge)
            .putBoolean(KEY_HAS_COMPLETED_ONBOARDING, state.hasCompletedOnboarding)
            .putString(KEY_NOTES_VIEW_MODE, state.notesViewMode.key)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "pixel_notes_appearance_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_FOLLOW_SYSTEM_COLORS = "follow_system_colors"
        private const val KEY_PITCH_BLACK_AMOLED = "pitch_black_amoled"
        private const val KEY_COLOR_PALETTE = "color_palette"
        private const val KEY_SHOW_SUPPORTER_BADGE = "show_supporter_badge"
        private const val KEY_HAS_COMPLETED_ONBOARDING = "has_completed_onboarding"
        private const val KEY_NOTES_VIEW_MODE = "notes_view_mode"
    }
}
