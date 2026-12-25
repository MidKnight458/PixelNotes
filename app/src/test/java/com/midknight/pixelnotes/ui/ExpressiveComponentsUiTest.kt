package com.midknight.pixelnotes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteWithPages
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.ui.components.ExpressiveButton
import com.midknight.pixelnotes.ui.components.ExpressiveIconButton
import com.midknight.pixelnotes.ui.components.FolderCard
import com.midknight.pixelnotes.ui.components.NoteCard
import com.midknight.pixelnotes.ui.theme.PixelNotesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ExpressiveComponentsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun expressiveButtonAndIconButtonRespectEnabledAndClick() {
        var buttonClicks = 0
        var iconClicks = 0
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveButton(text = "Save", onClick = { buttonClicks += 1 })
                    ExpressiveButton(text = "Disabled", onClick = { buttonClicks += 1 }, enabled = false)
                    ExpressiveIconButton(
                        icon = Icons.Default.Edit,
                        contentDescription = "Edit tool",
                        onClick = { iconClicks += 1 }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Disabled").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Edit tool").performClick()
        assertEquals(1, buttonClicks)
        assertEquals(1, iconClicks)
    }

    @Test
    fun noteCardDisplaysTypePageCountAudioAndSelectionState() {
        val noteWP = NoteWithPages(
            note = Note(id = 1, title = "Physics Lecture", content = "", date = "Dec 24", isInfinite = true),
            pages = listOf(
                PageEntity(
                    pageId = 1,
                    noteId = 1,
                    pageNumber = 0,
                    audioData = listOf(AudioData(id = "a1", uri = "/tmp/a.m4a", x = 0f, y = 0f, durationMs = 5000L))
                )
            )
        )
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                NoteCard(
                    noteWithPages = noteWP,
                    isSelected = false,
                    onClick = {},
                    onLongClick = {}
                )
            }
        }

        composeRule.onNodeWithText("Physics Lecture").assertIsDisplayed()
        composeRule.onNodeWithText("Infinite").assertIsDisplayed()
        composeRule.onNodeWithText("1 page").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("1 audio clips").assertIsDisplayed()
    }

    @Test
    fun folderCardDisplaysNameAndSelectedIndicator() {
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                FolderCard(
                    folder = FolderEntity(path = "Work", name = "Work"),
                    isSelected = true,
                    onClick = {},
                    onLongClick = {}
                )
            }
        }

        composeRule.onNodeWithText("Work").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Selected").assertIsDisplayed()
    }
}
