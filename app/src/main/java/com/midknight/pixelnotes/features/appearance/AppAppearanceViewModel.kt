package com.midknight.pixelnotes.features.appearance

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppAppearanceViewModel(
    private val store: AppAppearancePreferencesStore
) : ViewModel() {
    private val _state = MutableStateFlow(store.read())
    val state: StateFlow<AppAppearanceState> = _state.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        update { it.copy(themeMode = mode) }
    }

    fun setFollowSystemColors(enabled: Boolean) {
        update { it.copy(followSystemColors = enabled) }
    }

    fun setPitchBlackAmoled(enabled: Boolean) {
        update { it.copy(pitchBlackAmoled = enabled) }
    }

    fun selectColorPalette(palette: AppColorPalette) {
        update { it.copy(followSystemColors = false, colorPalette = palette) }
    }

    fun setShowSupporterBadge(enabled: Boolean) {
        update { it.copy(showSupporterBadge = enabled) }
    }

    fun markOnboardingCompleted() {
        update { it.copy(hasCompletedOnboarding = true) }
    }

    fun setNotesViewMode(mode: NotesViewMode) {
        update { it.copy(notesViewMode = mode) }
    }

    private fun update(transform: (AppAppearanceState) -> AppAppearanceState) {
        val next = transform(_state.value)
        store.write(next)
        _state.value = next
    }
}

class AppAppearanceViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AppAppearanceViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AppAppearanceViewModel(SharedPreferencesAppAppearanceStore(context)) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
