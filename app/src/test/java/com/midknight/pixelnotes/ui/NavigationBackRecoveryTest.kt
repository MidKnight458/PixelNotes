package com.midknight.pixelnotes.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.midknight.pixelnotes.ui.theme.PixelNotesTheme
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NavigationBackRecoveryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stuckTransitionAfterCompletedBackGestureRecoversToNotesScreen() {
        var currentScreen by mutableIntStateOf(1)
        lateinit var transitionState: SeekableTransitionState<Int>

        composeRule.setContent {
            transitionState = remember { SeekableTransitionState(1) }
            val scope = rememberCoroutineScope()
            PixelNotesTheme(dynamicColor = false) {
                LaunchedEffect(currentScreen) {
                    if (transitionState.currentState != currentScreen ||
                        transitionState.targetState != currentScreen
                    ) {
                        transitionState.animateTo(currentScreen)
                    }
                }
                val transition = rememberTransition(transitionState, label = "BackRecoveryTest")
                transition.AnimatedContent { screen ->
                    when (screen) {
                        0 -> Text("Notes List")
                        else -> Button(onClick = {
                            if (currentScreen == 1) currentScreen = 0
                            val destination = currentScreen
                            scope.launch {
                                transitionState.animateTo(destination)
                            }
                        }) {
                            Text("Editor Back")
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(1, transitionState.currentState)
        }

        composeRule.runOnUiThread {
            currentScreen = 0
        }
        composeRule.waitForIdle()

        assertEquals(0, transitionState.currentState)
        assertEquals(0, transitionState.targetState)
        composeRule.onNodeWithText("Notes List").assertIsDisplayed()
    }

    @Test
    fun midSeekBackTransitionStillConvergesToViewModelScreenZero() {
        var currentScreen by mutableIntStateOf(1)
        lateinit var transitionState: SeekableTransitionState<Int>
        lateinit var uiScope: kotlinx.coroutines.CoroutineScope

        composeRule.setContent {
            transitionState = remember { SeekableTransitionState(1) }
            uiScope = rememberCoroutineScope()
            PixelNotesTheme(dynamicColor = false) {
                LaunchedEffect(currentScreen) {
                    if (transitionState.currentState != currentScreen ||
                        transitionState.targetState != currentScreen
                    ) {
                        transitionState.animateTo(currentScreen)
                    }
                }
                val transition = rememberTransition(transitionState, label = "BackSeekRecoveryTest")
                transition.AnimatedContent { screen ->
                    when (screen) {
                        0 -> Text("Notes List")
                        else -> Text("Editor Screen")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.runOnIdle {
            uiScope.launch {
                transitionState.seekTo(0.4f, 0)
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(1, transitionState.currentState)
            assertEquals(0, transitionState.targetState)
            currentScreen = 0
        }
        composeRule.waitForIdle()

        assertEquals(0, transitionState.currentState)
        assertEquals(0, transitionState.targetState)
        composeRule.onNodeWithText("Notes List").assertIsDisplayed()
    }
}
