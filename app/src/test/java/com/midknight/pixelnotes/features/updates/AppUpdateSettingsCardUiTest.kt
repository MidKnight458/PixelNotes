package com.midknight.pixelnotes.features.updates

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.midknight.pixelnotes.features.updates.domain.AppUpdateInfo
import com.midknight.pixelnotes.features.updates.domain.AppVersion
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateState
import com.midknight.pixelnotes.features.updates.ui.AppUpdateSettingsCard
import com.midknight.pixelnotes.ui.theme.PixelNotesTheme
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
class AppUpdateSettingsCardUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsCardShowsVersionAndActions() {
        var checkClicks = 0
        var openClicks = 0
        val update = AppUpdateInfo(
            tagName = "v1.6.0",
            version = AppVersion(1, 6, 0),
            releaseNotes = "Expressive redesign",
            apkDownloadUrl = URI("https://github.com/MidKnight458/PixelNotes/releases/download/v1.6.0/PixelNotes-v1.6.0.apk"),
            apkFileName = "PixelNotes-v1.6.0.apk",
            apkSizeBytes = 1024L,
            htmlUrl = URI("https://github.com/MidKnight458/PixelNotes/releases/tag/v1.6.0"),
            publishedAt = Instant.parse("2026-12-24T12:00:00Z")
        )
        composeRule.setContent {
            PixelNotesTheme(dynamicColor = false) {
                AppUpdateSettingsCard(
                    state = AppUpdateState(
                        installedVersion = AppVersion(1, 5, 0),
                        availableUpdate = update,
                        downloadedApkPath = "/tmp/PixelNotes-v1.6.0.apk"
                    ),
                    onToggleAutoDownload = {},
                    onCheckForUpdates = { checkClicks += 1 },
                    onOpenUpdateDialog = { openClicks += 1 }
                )
            }
        }

        composeRule.onNodeWithText("v1.5.0").assertIsDisplayed()
        composeRule.onNodeWithText("Check for Updates").performClick()
        composeRule.onNodeWithText("Install Now").performClick()
        assertEquals(1, checkClicks)
        assertEquals(1, openClicks)
    }
}
