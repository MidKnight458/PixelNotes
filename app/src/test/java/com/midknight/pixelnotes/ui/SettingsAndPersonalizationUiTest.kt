package com.midknight.pixelnotes.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.midknight.pixelnotes.features.appearance.AppAppearanceState
import com.midknight.pixelnotes.features.appearance.AppColorPalette
import com.midknight.pixelnotes.features.appearance.ThemeMode
import com.midknight.pixelnotes.features.sync.DriveMediaStatus
import com.midknight.pixelnotes.features.sync.RealtimeSyncStatus
import com.midknight.pixelnotes.features.sync.RealtimeSyncUiState
import com.midknight.pixelnotes.features.updates.domain.AppVersion
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateState
import com.midknight.pixelnotes.ui.components.SupporterAvatar
import com.midknight.pixelnotes.ui.screens.CloudBackupSubScreen
import com.midknight.pixelnotes.ui.screens.PersonalizationSubScreen
import com.midknight.pixelnotes.ui.screens.ProfileDialog
import com.midknight.pixelnotes.ui.screens.SettingsContent
import com.midknight.pixelnotes.ui.screens.SettingsSection
import com.midknight.pixelnotes.ui.screens.SupportPixelNotesSubScreen
import com.midknight.pixelnotes.ui.screens.WelcomeGuideScreen
import com.midknight.pixelnotes.ui.theme.PixelNotesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SettingsAndPersonalizationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsHubShowsWorkspaceAndApplicationTilesAndNavigates() {
        val clickedSections = mutableListOf<SettingsSection>()
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                SettingsContent(
                    currentSection = SettingsSection.HUB,
                    appearanceState = AppAppearanceState(),
                    updateState = AppUpdateState(installedVersion = AppVersion(1, 7, 0)),
                    supportsDynamicColor = true,
                    customFonts = emptyList(),
                    userEmail = null,
                    userName = null,
                    userPhotoUri = null,
                    isSyncing = false,
                    isCleaning = false,
                    onSelectSection = { clickedSections.add(it) },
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

        val listNode = composeRule.onNode(hasScrollAction())
        listNode.performScrollToNode(hasText("Workspace"))
        composeRule.onNodeWithText("Workspace").assertIsDisplayed()
        composeRule.onNodeWithText("Cloud sync & backups").assertIsDisplayed()
        composeRule.onNodeWithText("Storage management").assertIsDisplayed()
        composeRule.onNodeWithText("Custom fonts").assertIsDisplayed()

        listNode.performScrollToNode(hasText("Personalization"))
        composeRule.onNodeWithText("Personalization").assertIsDisplayed()
        composeRule.onNodeWithText("Personalization").performClick()

        listNode.performScrollToNode(hasText("Support Pixel Notes"))
        composeRule.onNodeWithText("Support Pixel Notes").assertIsDisplayed()
        composeRule.onNodeWithText("Support Pixel Notes").performClick()

        listNode.performScrollToNode(hasText("App updates"))
        composeRule.onNodeWithText("App updates").assertIsDisplayed()
        listNode.performScrollToNode(hasText("Welcome guide"))
        composeRule.onNodeWithText("Welcome guide").assertIsDisplayed()

        assertEquals(
            listOf(SettingsSection.PERSONALIZATION, SettingsSection.SUPPORT),
            clickedSections
        )
    }

    @Test
    fun personalizationSubScreenChangesThemeModePitchBlackAndPalette() {
        var state by mutableStateOf(AppAppearanceState(followSystemColors = true))
        composeRule.setContent {
            PixelNotesTheme(appearanceState = state, supportsDynamicColor = true) {
                PersonalizationSubScreen(
                    appearanceState = state,
                    supportsDynamicColor = true,
                    onThemeModeSelected = { state = state.copy(themeMode = it) },
                    onToggleFollowSystemColors = { state = state.copy(followSystemColors = it) },
                    onTogglePitchBlackAmoled = { state = state.copy(pitchBlackAmoled = it) },
                    onSelectColorPalette = {
                        state = state.copy(followSystemColors = false, colorPalette = it)
                    }
                )
            }
        }

        composeRule.onNodeWithText("Live preview").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Pitch black (AMOLED)").performClick()
        composeRule.onNodeWithContentDescription("Violet").performClick()

        assertEquals(ThemeMode.DARK, state.themeMode)
        assertTrue(state.pitchBlackAmoled)
        assertEquals(AppColorPalette.VIOLET, state.colorPalette)
        assertEquals(false, state.followSystemColors)
    }

    @Test
    fun supportSubScreenOpensPayPalAndTogglesSupporterRing() {
        var payPalClicks = 0
        var state by mutableStateOf(AppAppearanceState(showSupporterBadge = false))
        composeRule.setContent {
            PixelNotesTheme(appearanceState = state, supportsDynamicColor = false) {
                SupportPixelNotesSubScreen(
                    appearanceState = state,
                    userName = "Alex",
                    userPhotoUri = null,
                    onOpenPayPal = { payPalClicks += 1 },
                    onToggleSupporterBadge = { state = state.copy(showSupporterBadge = it) }
                )
            }
        }

        composeRule.onNodeWithText("Standard profile avatar").assertIsDisplayed()
        composeRule.onNodeWithText("Support via PayPal").performClick()
        assertEquals(1, payPalClicks)

        composeRule.onNodeWithText("Show supporter badge").performClick()
        assertTrue(state.showSupporterBadge)
        composeRule.onNodeWithText("Blue supporter ring active").assertIsDisplayed()
    }

    @Test
    fun supporterAvatarExposesRingSemanticsWhenEnabled() {
        var showRing by mutableStateOf(false)
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                SupporterAvatar(
                    photoUri = null,
                    showSupporterRing = showRing,
                    size = 48.dp,
                    contentDescription = "Profile avatar"
                )
            }
        }

        composeRule.onNodeWithContentDescription("Profile avatar").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Standard avatar")
        )

        composeRule.runOnIdle { showRing = true }

        composeRule.onNodeWithContentDescription("Profile avatar").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Supporter badge active")
        )
    }

    @Test
    fun welcomeGuideAdvancesStepsAndCompletes() {
        var finished = 0
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                WelcomeGuideScreen(
                    appearanceState = AppAppearanceState(),
                    updateState = AppUpdateState(installedVersion = AppVersion(1, 7, 0)),
                    supportsDynamicColor = true,
                    userName = null,
                    userPhotoUri = null,
                    onThemeModeSelected = {},
                    onToggleFollowSystemColors = {},
                    onTogglePitchBlackAmoled = {},
                    onSelectColorPalette = {},
                    onToggleAutoDownloadUpdates = {},
                    onToggleSupporterBadge = {},
                    onOpenPayPal = {},
                    onFinish = { finished += 1 }
                )
            }
        }

        composeRule.onNodeWithText("Step 1 of 4").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Step 2 of 4").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Step 3 of 4").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Step 4 of 4").assertIsDisplayed()
        composeRule.onNodeWithText("Get started").performClick()

        assertEquals(1, finished)
    }

    @Test
    fun welcomeGuideSkipCompletesImmediately() {
        var finished = 0
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                WelcomeGuideScreen(
                    appearanceState = AppAppearanceState(),
                    updateState = AppUpdateState(installedVersion = AppVersion(1, 7, 0)),
                    supportsDynamicColor = true,
                    userName = null,
                    userPhotoUri = null,
                    onThemeModeSelected = {},
                    onToggleFollowSystemColors = {},
                    onTogglePitchBlackAmoled = {},
                    onSelectColorPalette = {},
                    onToggleAutoDownloadUpdates = {},
                    onToggleSupporterBadge = {},
                    onOpenPayPal = {},
                    onFinish = { finished += 1 }
                )
            }
        }

        composeRule.onNodeWithText("Skip").performClick()
        assertEquals(1, finished)
    }

    @Test
    fun cloudBackupSubScreenShowsFirebaseSyncAndHiddenDriveConsentWithoutManualBackup() {
        var syncClicked = 0
        var authorizeClicked = 0
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                CloudBackupSubScreen(
                    userEmail = "user@example.com",
                    userName = "User",
                    userPhotoUri = null,
                    showSupporterBadge = false,
                    isSyncing = false,
                    syncState = RealtimeSyncUiState(
                        status = RealtimeSyncStatus.SYNCED,
                        isConfigured = true,
                        isSignedIn = true,
                        driveMediaStatus = DriveMediaStatus.NEEDS_CONSENT,
                        hasPendingDriveConsent = true
                    ),
                    onSyncNow = { syncClicked += 1 },
                    onAuthorizeDriveMedia = { authorizeClicked += 1 },
                    onSignIn = {},
                    onSignOut = {},
                    onPurgeCloudData = {},
                    onLocalBackup = {},
                    onLocalRestore = {}
                )
            }
        }

        composeRule.onNodeWithText("Firebase realtime sync").assertIsDisplayed()
        composeRule.onNodeWithText("Hidden media storage (Google Drive)").assertIsDisplayed()
        composeRule.onNodeWithText("Sync now").performClick()
        composeRule.onNodeWithText("Authorize").performClick()
        composeRule.onNodeWithText("Backup to Drive").assertDoesNotExist()
        composeRule.onNodeWithText("Restore from Drive").assertDoesNotExist()
        assertEquals(1, syncClicked)
        assertEquals(1, authorizeClicked)
    }

    @Test
    fun profileDialogShowsFirebaseSyncAndHiddenDriveMediaStatus() {
        var syncClicked = 0
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                ProfileDialog(
                    userEmail = "user@example.com",
                    userName = "User",
                    userPhotoUri = null,
                    isSyncing = false,
                    syncState = RealtimeSyncUiState(
                        status = RealtimeSyncStatus.SYNCED,
                        isConfigured = true,
                        isSignedIn = true,
                        driveMediaStatus = DriveMediaStatus.CONNECTED
                    ),
                    onDismiss = {},
                    onSignOut = {},
                    onSignIn = {},
                    onSyncNow = { syncClicked += 1 },
                    onPurge = {},
                    onLocalBackup = {},
                    onLocalRestore = {}
                )
            }
        }

        composeRule.onNodeWithText("Firebase synced · Tap to sync now").assertIsDisplayed()
        composeRule.onNodeWithText("Media stored privately in Google Drive").assertIsDisplayed()
        composeRule.onNodeWithText("Backup to Drive").assertDoesNotExist()
        composeRule.onNodeWithText("Restore from Drive").assertDoesNotExist()
        composeRule.onNodeWithText("Firebase synced · Tap to sync now").performClick()
        assertEquals(1, syncClicked)
    }

    @Test
    fun cloudBackupSubScreenShowsQueuedOperationsCount() {
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                CloudBackupSubScreen(
                    userEmail = "user@example.com",
                    userName = "User",
                    userPhotoUri = null,
                    showSupporterBadge = false,
                    isSyncing = false,
                    syncState = RealtimeSyncUiState(
                        status = RealtimeSyncStatus.ERROR,
                        isConfigured = true,
                        isSignedIn = true,
                        queuedOperations = 2
                    ),
                    onSyncNow = {},
                    onAuthorizeDriveMedia = {},
                    onSignIn = {},
                    onSignOut = {},
                    onPurgeCloudData = {},
                    onLocalBackup = {},
                    onLocalRestore = {}
                )
            }
        }

        composeRule.onNodeWithText("2 queued · auto-syncs when online").assertIsDisplayed()
    }

    @Test
    fun profileDialogShowsQueuedOperationsCount() {
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                ProfileDialog(
                    userEmail = "user@example.com",
                    userName = "User",
                    userPhotoUri = null,
                    isSyncing = false,
                    syncState = RealtimeSyncUiState(
                        status = RealtimeSyncStatus.ERROR,
                        isConfigured = true,
                        isSignedIn = true,
                        queuedOperations = 2
                    ),
                    onDismiss = {},
                    onSignOut = {},
                    onSignIn = {},
                    onSyncNow = {},
                    onPurge = {},
                    onLocalBackup = {},
                    onLocalRestore = {}
                )
            }
        }

        composeRule.onNodeWithText("2 pending · background sync queued").assertIsDisplayed()
    }
}
