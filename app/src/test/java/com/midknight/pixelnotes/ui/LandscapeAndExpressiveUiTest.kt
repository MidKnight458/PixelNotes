package com.midknight.pixelnotes.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.AudioData
import com.midknight.pixelnotes.features.appearance.AppAppearanceState
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateState
import com.midknight.pixelnotes.ui.components.AudioRecordingBar
import com.midknight.pixelnotes.ui.components.AudioSaveReviewDialog
import com.midknight.pixelnotes.ui.components.ExpressiveWavyProgressIndicator
import com.midknight.pixelnotes.ui.components.FloatingAudioMiniPlayer
import com.midknight.pixelnotes.ui.components.PagesSidebar
import com.midknight.pixelnotes.ui.screens.SettingsContent
import com.midknight.pixelnotes.ui.screens.SettingsSection
import com.midknight.pixelnotes.ui.theme.PixelNotesTheme
import com.midknight.pixelnotes.ui.viewmodels.PendingRecordedAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class LandscapeAndExpressiveUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsHubAndSubScreensRenderInLandscapeWithoutCrashing() {
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                SettingsContent(
                    currentSection = SettingsSection.HUB,
                    appearanceState = AppAppearanceState(),
                    updateState = AppUpdateState(),
                    supportsDynamicColor = true,
                    customFonts = emptyList(),
                    userEmail = "test@example.com",
                    userName = "Tester",
                    userPhotoUri = null,
                    isSyncing = false,
                    isCleaning = false,
                    onSelectSection = {},
                    onNavigateBack = {},
                    onThemeModeSelected = {},
                    onToggleFollowSystemColors = {},
                    onTogglePitchBlackAmoled = {},
                    onSelectColorPalette = {},
                    onToggleSupporterBadge = {},
                    onOpenPayPal = {},
                    onFinishWelcomeGuide = {},
                    onSignIn = {},
                    onSignOut = {},
                    onBackupToCloud = {},
                    onRestoreFromCloud = {},
                    onPurgeCloudData = {},
                    onLocalBackup = {},
                    onLocalRestore = {},
                    onFreeUpSpace = {},
                    onInstallFontClick = {},
                    onDeleteFont = {},
                    onToggleAutoDownloadUpdates = {},
                    onCheckForUpdates = {},
                    onOpenUpdateDialog = {}
                )
            }
        }

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Cloud sync & backups").assertIsDisplayed()
        composeRule.onNodeWithText("Personalization").assertIsDisplayed()
    }

    @Test
    fun wavyProgressIndicatorRendersDeterminateAndIndeterminateModes() {
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                Column {
                    ExpressiveWavyProgressIndicator(progress = 0.55f)
                    ExpressiveWavyProgressIndicator(progress = null)
                }
            }
        }

        composeRule.waitForIdle()
    }

    @Test
    fun audioRecordingBarAndSaveDialogSupportPauseAndLinkFlow() {
        var pausedClicked = 0
        var savedTitle = ""
        var pinRequested = false

        val draft = PendingRecordedAudio(
            filePath = "/tmp/sample.m4a",
            pageIndex = 0,
            durationMs = 12_000L,
            anchorX = 300f,
            anchorY = 400f,
            anchorWidth = 200f,
            anchorHeight = 160f,
            linkedObjectId = "img_1",
            linkedObjectType = "image"
        )

        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                Column {
                    AudioRecordingBar(
                        recordingDurationMs = 5_000L,
                        recordingAmplitude = 7_500f,
                        isPaused = false,
                        onPauseResume = { pausedClicked += 1 },
                        onCancel = {},
                        onStopAndSave = {}
                    )
                    AudioSaveReviewDialog(
                        draft = draft,
                        defaultTitle = "Lecture Clip",
                        onSave = { title, pin ->
                            savedTitle = title
                            pinRequested = pin
                        },
                        onDiscard = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Save voice note").assertIsDisplayed()
        composeRule.onNodeWithText("Save & link to page object").performClick()
        assertEquals("Lecture Clip", savedTitle)
        assertTrue(pinRequested)
        assertEquals(0, pausedClicked)
    }

    @Test
    fun floatingAudioMiniPlayerTriggersFocusCallback() {
        var focused = false
        val audio = AudioData(
            id = "a1",
            uri = "/tmp/a1.m4a",
            x = 200f,
            y = 300f,
            durationMs = 18_000L,
            title = "Diagram explanation"
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                FloatingAudioMiniPlayer(
                    audios = listOf(audio),
                    activeAudioId = "a1",
                    isPlaying = true,
                    playbackProgress = 0.4f,
                    currentAudioDurationMs = 18_000L,
                    onTogglePlay = {},
                    onSeek = {},
                    onFocus = { focused = true },
                    onStop = {}
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.onNodeWithText("Diagram explanation").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Focus linked object").performClick()
        composeRule.mainClock.advanceTimeBy(200L)
        assertTrue(focused)
    }

    @Test
    fun pagesSidebarCollapsesInLandscapeWithoutNegativePaddingCrash() {
        var expanded by mutableStateOf(true)
        val pages = listOf(
            PageEntity(pageId = 1, noteId = 1, pageNumber = 0, paperStyle = 0),
            PageEntity(pageId = 2, noteId = 1, pageNumber = 1, paperStyle = 1)
        )

        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                Row(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandHorizontally(
                            expandFrom = Alignment.Start,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) + slideInHorizontally(initialOffsetX = { -it }),
                        exit = shrinkHorizontally(
                            shrinkTowards = Alignment.Start,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) + slideOutHorizontally(targetOffsetX = { -it })
                    ) {
                        PagesSidebar(
                            pages = pages,
                            activePageIndex = 0,
                            hasCopiedPage = false,
                            onSelectPage = {},
                            onAddPage = {},
                            onInsertPageBefore = {},
                            onInsertPageAfter = {},
                            onCopyPage = {},
                            onPastePageAfter = {},
                            onDuplicatePage = {},
                            onMovePage = { _, _ -> },
                            onUpdatePagePaperStyle = { _, _ -> },
                            onClearPage = {},
                            onDeletePage = {},
                            onCollapse = { expanded = false }
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }

        composeRule.onNodeWithText("Pages (2)").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Collapse pages sidebar").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertTrue(!expanded)
    }
}
