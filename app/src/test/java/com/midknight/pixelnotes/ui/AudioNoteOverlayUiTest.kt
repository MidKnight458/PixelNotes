package com.midknight.pixelnotes.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.ui.components.AudioRecordingBar
import com.midknight.pixelnotes.ui.components.FloatingAudioPlayer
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
    fun recordingBarShowsDurationAndHandlesCancelOrSave() {
        var cancelClicks = 0
        var saveClicks = 0
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                AudioRecordingBar(
                    recordingDurationMs = 12_000L,
                    recordingAmplitude = 8000f,
                    onCancel = { cancelClicks += 1 },
                    onStopAndSave = { saveClicks += 1 }
                )
            }
        }

        composeRule.onNodeWithText("Recording 0:12").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Cancel recording").performClick()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(1, cancelClicks)
        assertEquals(1, saveClicks)
    }

    @Test
    fun floatingAudioPlayerShowsClipsAndPlaybackControls() {
        val clip = AudioData(id = "a1", uri = "/tmp/a.m4a", x = 0f, y = 0f, durationMs = 65_000L)
        var toggleClicks = 0
        var stopClicks = 0
        var deleteClicks = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                FloatingAudioPlayer(
                    audios = listOf(clip),
                    activeAudioId = "a1",
                    isPlaying = true,
                    playbackProgress = 0.5f,
                    currentAudioDurationMs = 65_000L,
                    onTogglePlay = { toggleClicks += 1 },
                    onSeek = {},
                    onStop = { stopClicks += 1 },
                    onDelete = { deleteClicks += 1 }
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.onNodeWithText("Clip 1 · 1:05").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pause audio").performClick()
        composeRule.onNodeWithContentDescription("Delete audio clip").performClick()
        composeRule.onNodeWithContentDescription("Close audio player").performClick()
        composeRule.mainClock.advanceTimeBy(200L)
        assertEquals(1, toggleClicks)
        assertEquals(1, deleteClicks)
        assertEquals(1, stopClicks)
    }
}
