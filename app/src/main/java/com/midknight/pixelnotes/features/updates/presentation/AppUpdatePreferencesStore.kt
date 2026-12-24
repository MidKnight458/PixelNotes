package com.midknight.pixelnotes.features.updates.presentation

import android.content.Context

interface AppUpdatePreferencesStore {
    fun readAutoDownloadEnabled(): Boolean
    fun writeAutoDownloadEnabled(enabled: Boolean)
}

class SharedPreferencesAppUpdateStore(
    context: Context
) : AppUpdatePreferencesStore {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun readAutoDownloadEnabled(): Boolean {
        return preferences.getBoolean(KEY_AUTO_DOWNLOAD_ENABLED, false)
    }

    override fun writeAutoDownloadEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_AUTO_DOWNLOAD_ENABLED, enabled).apply()
    }

    companion object {
        const val PREFS_NAME = "pixel_notes_update_prefs"
        const val KEY_AUTO_DOWNLOAD_ENABLED = "auto_download_enabled"
    }
}
