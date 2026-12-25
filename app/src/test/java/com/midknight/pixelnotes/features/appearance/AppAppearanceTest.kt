package com.midknight.pixelnotes.features.appearance

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.midknight.pixelnotes.ui.theme.applyPitchBlackAmoled
import com.midknight.pixelnotes.ui.theme.colorSchemeForPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class InMemoryAppearancePreferencesStore(
    initial: AppAppearanceState = AppAppearanceState()
) : AppAppearancePreferencesStore {
    private var current = initial

    override fun read(): AppAppearanceState = current

    override fun write(state: AppAppearanceState) {
        current = state
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppAppearanceTest {

    @Test
    fun defaultsMatchExpectedInitialAppearance() {
        val store = InMemoryAppearancePreferencesStore()
        val viewModel = AppAppearanceViewModel(store)
        val state = viewModel.state.value

        assertEquals(ThemeMode.SYSTEM, state.themeMode)
        assertTrue(state.followSystemColors)
        assertFalse(state.pitchBlackAmoled)
        assertEquals(AppColorPalette.COBALT_BLUE, state.colorPalette)
        assertFalse(state.showSupporterBadge)
        assertFalse(state.hasCompletedOnboarding)
        assertEquals(NotesViewMode.GRID, state.notesViewMode)
    }

    @Test
    fun mutationsPersistAndReloadInFreshViewModel() {
        val store = InMemoryAppearancePreferencesStore()
        val first = AppAppearanceViewModel(store)

        first.setThemeMode(ThemeMode.DARK)
        first.setPitchBlackAmoled(true)
        first.selectColorPalette(AppColorPalette.VIOLET)
        first.setShowSupporterBadge(true)
        first.markOnboardingCompleted()
        first.setNotesViewMode(NotesViewMode.COMPACT_LIST)

        val reloaded = AppAppearanceViewModel(store).state.value
        assertEquals(ThemeMode.DARK, reloaded.themeMode)
        assertFalse(reloaded.followSystemColors)
        assertTrue(reloaded.pitchBlackAmoled)
        assertEquals(AppColorPalette.VIOLET, reloaded.colorPalette)
        assertTrue(reloaded.showSupporterBadge)
        assertTrue(reloaded.hasCompletedOnboarding)
        assertEquals(NotesViewMode.COMPACT_LIST, reloaded.notesViewMode)
    }

    @Test
    fun selectingPaletteDisablesFollowSystemColors() {
        val store = InMemoryAppearancePreferencesStore(
            AppAppearanceState(followSystemColors = true, colorPalette = AppColorPalette.COBALT_BLUE)
        )
        val viewModel = AppAppearanceViewModel(store)

        viewModel.selectColorPalette(AppColorPalette.EMERALD)

        val state = viewModel.state.value
        assertFalse(state.followSystemColors)
        assertEquals(AppColorPalette.EMERALD, state.colorPalette)

        viewModel.setFollowSystemColors(true)
        assertTrue(viewModel.state.value.followSystemColors)
    }

    @Test
    fun settingsSummaryReflectsModeAmoledAndDynamicSupport() {
        val systemDynamic = AppAppearanceState()
        assertEquals("System · System colors", systemDynamic.settingsSummary(supportsDynamicColor = true))
        assertEquals("System · Cobalt Blue", systemDynamic.settingsSummary(supportsDynamicColor = false))

        val darkAmoledViolet = AppAppearanceState(
            themeMode = ThemeMode.DARK,
            followSystemColors = false,
            pitchBlackAmoled = true,
            colorPalette = AppColorPalette.VIOLET
        )
        assertEquals("Dark · Pitch black · Violet", darkAmoledViolet.settingsSummary(supportsDynamicColor = true))

        val lightAmoledCobalt = AppAppearanceState(
            themeMode = ThemeMode.LIGHT,
            followSystemColors = false,
            pitchBlackAmoled = true,
            colorPalette = AppColorPalette.COBALT_BLUE
        )
        assertEquals("Light · Cobalt Blue", lightAmoledCobalt.settingsSummary(supportsDynamicColor = true))
    }

    @Test
    fun allEightPalettesBuildDistinctLightAndDarkSchemes() {
        val lightPrimaries = mutableSetOf<Color>()
        val darkPrimaries = mutableSetOf<Color>()

        assertEquals(8, AppColorPalette.entries.size)
        AppColorPalette.entries.forEach { palette ->
            val light = colorSchemeForPalette(palette, darkTheme = false)
            val dark = colorSchemeForPalette(palette, darkTheme = true)
            assertNotEquals(light.background, dark.background)
            lightPrimaries.add(light.primary)
            darkPrimaries.add(dark.primary)
        }

        assertEquals(8, lightPrimaries.size)
        assertEquals(8, darkPrimaries.size)
    }

    @Test
    fun pitchBlackAmoledOverridesDarkSurfaceRolesToTrueBlack() {
        val baseDark = colorSchemeForPalette(AppColorPalette.OCEAN_TEAL, darkTheme = true)
        val amoled = applyPitchBlackAmoled(baseDark)

        assertEquals(Color.Black, amoled.background)
        assertEquals(Color.Black, amoled.surface)
        assertEquals(Color.Black, amoled.surfaceContainerLowest)
        assertEquals(baseDark.primary, amoled.primary)
    }

    @Test
    fun payPalSupportUrlMatchesExpectedQrLink() {
        assertEquals(
            "https://www.paypal.com/qrcodes/p2pqrc/3FGSKN683SWL8",
            PAYPAL_SUPPORT_URL
        )
    }

    @Test
    fun sharedPreferencesStoreSurvivesClearingUserAuthPrefs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authPrefs = context.getSharedPreferences("pixel_notes_prefs", Context.MODE_PRIVATE)
        authPrefs.edit().putString("user_email", "demo@example.com").commit()

        val appearanceStore = SharedPreferencesAppAppearanceStore(context)
        val saved = AppAppearanceState(
            themeMode = ThemeMode.DARK,
            followSystemColors = false,
            pitchBlackAmoled = true,
            colorPalette = AppColorPalette.CRIMSON_ROSE,
            showSupporterBadge = true,
            hasCompletedOnboarding = true,
            notesViewMode = NotesViewMode.LIST
        )
        appearanceStore.write(saved)

        authPrefs.edit().clear().commit()

        val reloaded = SharedPreferencesAppAppearanceStore(context).read()
        assertEquals(saved, reloaded)
    }
}
