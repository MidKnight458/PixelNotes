package com.midknight.pixelnotes.features.updates

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.midknight.pixelnotes.features.updates.domain.AppUpdateInfo
import com.midknight.pixelnotes.features.updates.domain.AppVersion
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateState
import com.midknight.pixelnotes.features.updates.ui.AppUpdateDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.URI
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AppUpdateDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleUpdate = AppUpdateInfo(
        tagName = "v1.5.0",
        version = AppVersion(1, 5, 0),
        releaseNotes = "Added in-app auto-updater via GitHub Releases.",
        apkDownloadUrl = URI("https://github.com/MidKnight458/PixelNotes/releases/download/v1.5.0/PixelNotes-v1.5.0.apk"),
        apkFileName = "PixelNotes-v1.5.0.apk",
        apkSizeBytes = 10L * 1024L * 1024L,
        htmlUrl = URI("https://github.com/MidKnight458/PixelNotes/releases/tag/v1.5.0"),
        publishedAt = Instant.parse("2026-12-24T12:00:00Z")
    )

    @Test
    fun availableStateShowsVersionComparisonAndDownloadAction() {
        var downloadClicked = 0
        composeRule.setContent {
            MaterialTheme {
                AppUpdateDialog(
                    state = AppUpdateState(
                        installedVersion = AppVersion(1, 4, 2),
                        availableUpdate = sampleUpdate
                    ),
                    installReadyPrompt = false,
                    onDismiss = {},
                    onDownloadAndInstall = { downloadClicked += 1 },
                    onContinueInBackground = {},
                    onCancelDownload = {},
                    onInstallNow = {},
                    onOpenPermissionSettings = {},
                    onOpenGitHub = {}
                )
            }
        }

        composeRule.onNodeWithText("v1.4.2 \u2192 v1.5.0").assertIsDisplayed()
        composeRule.onNodeWithText("Download size: 10.0 MB").assertIsDisplayed()
        composeRule.onNodeWithText("Added in-app auto-updater via GitHub Releases.").assertIsDisplayed()
        composeRule.onNodeWithText("Download & Install").performClick()
        assertEquals(1, downloadClicked)
    }

    @Test
    fun downloadingStateShowsProgressAndHandlesBackgroundOrCancel() {
        var backgroundClicks = 0
        var cancelClicks = 0
        var dismissClicks = 0
        composeRule.setContent {
            MaterialTheme {
                AppUpdateDialog(
                    state = AppUpdateState(
                        installedVersion = AppVersion(1, 4, 2),
                        availableUpdate = sampleUpdate,
                        isDownloading = true,
                        downloadProgress = 0.5f,
                        receivedBytes = 5L * 1024L * 1024L,
                        totalBytes = 10L * 1024L * 1024L
                    ),
                    installReadyPrompt = false,
                    onDismiss = { dismissClicks += 1 },
                    onDownloadAndInstall = {},
                    onContinueInBackground = { backgroundClicks += 1 },
                    onCancelDownload = { cancelClicks += 1 },
                    onInstallNow = {},
                    onOpenPermissionSettings = {},
                    onOpenGitHub = {}
                )
            }
        }

        composeRule.onNodeWithText("50%").assertIsDisplayed()
        composeRule.onNodeWithText("5.0 MB / 10.0 MB").assertIsDisplayed()
        composeRule.onNodeWithText("Continue in background").performClick()
        assertEquals(1, backgroundClicks)
        assertEquals(1, dismissClicks)
        assertEquals(0, cancelClicks)

        composeRule.onNodeWithText("Cancel download").performClick()
        assertEquals(1, cancelClicks)
    }

    @Test
    fun readyToInstallStateShowsInstallNowAndPermissionPrompt() {
        var installClicks = 0
        var settingsClicks = 0
        composeRule.setContent {
            MaterialTheme {
                AppUpdateDialog(
                    state = AppUpdateState(
                        installedVersion = AppVersion(1, 4, 2),
                        availableUpdate = sampleUpdate,
                        downloadedApkPath = "/tmp/PixelNotes-v1.5.0.apk",
                        needsInstallPermission = true
                    ),
                    installReadyPrompt = true,
                    onDismiss = {},
                    onDownloadAndInstall = {},
                    onContinueInBackground = {},
                    onCancelDownload = {},
                    onInstallNow = { installClicks += 1 },
                    onOpenPermissionSettings = { settingsClicks += 1 },
                    onOpenGitHub = {}
                )
            }
        }

        composeRule.onNodeWithText("Update Ready to Install").assertIsDisplayed()
        composeRule.onNodeWithText("Open Settings").performClick()
        composeRule.onNodeWithText("Install now").performClick()
        assertEquals(1, settingsClicks)
        assertEquals(1, installClicks)
    }
}
