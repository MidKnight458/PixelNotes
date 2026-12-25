package com.midknight.pixelnotes.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.ui.components.AudioRecordingBar
import com.midknight.pixelnotes.ui.components.FloatingAudioMiniPlayer
import com.midknight.pixelnotes.ui.theme.PixelNotesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AudioNoteOverlayUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun recordingBarShowsDurationPauseAndDiscardConfirmation() {
        var cancelClicks = 0
        var saveClicks = 0
        var pauseClicks = 0
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                AudioRecordingBar(
                    recordingDurationMs = 12_000L,
                    recordingAmplitude = 8000f,
                    isPaused = false,
                    onPauseResume = { pauseClicks += 1 },
                    onCancel = { cancelClicks += 1 },
                    onStopAndSave = { saveClicks += 1 }
                )
            }
        }

        composeRule.onNodeWithText("Recording · 0:12").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pause recording").performClick()
        composeRule.onNodeWithContentDescription("Cancel recording").performClick()
        composeRule.onNodeWithText("Discard recording?").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.onNodeWithText("Done").performClick()
        assertEquals(1, pauseClicks)
        assertEquals(1, cancelClicks)
        assertEquals(1, saveClicks)
    }

    @Test
    fun floatingAudioMiniPlayerShowsControlsAndFocusAction() {
        val clip = AudioData(
            id = "a1",
            uri = "/tmp/a.m4a",
            x = 200f,
            y = 300f,
            durationMs = 65_000L,
            title = "Key formula"
        )
        var toggleClicks = 0
        var stopClicks = 0
        var focusClicks = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                FloatingAudioMiniPlayer(
                    audios = listOf(clip),
                    activeAudioId = "a1",
                    isPlaying = true,
                    playbackProgress = 0.5f,
                    currentAudioDurationMs = 65_000L,
                    onTogglePlay = { toggleClicks += 1 },
                    onSeek = {},
                    onFocus = { focusClicks += 1 },
                    onStop = { stopClicks += 1 }
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.onNodeWithText("Key formula").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pause audio").performClick()
        composeRule.onNodeWithContentDescription("Focus linked object").performClick()
        composeRule.onNodeWithContentDescription("Close audio player").performClick()
        composeRule.mainClock.advanceTimeBy(200L)
        assertEquals(1, toggleClicks)
        assertEquals(1, focusClicks)
        assertEquals(1, stopClicks)
    }
}
