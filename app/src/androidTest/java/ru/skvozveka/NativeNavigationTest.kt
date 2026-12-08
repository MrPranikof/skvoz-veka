package ru.skvozveka

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun transitionKeepsDistinctDestinationsThenDisposesOutgoingScreen() {
        val destination = mutableStateOf("battle")
        compose.mainClock.autoAdvance = false
        compose.setContent {
            GameTheme {
                ScreenTransition(destination.value) { screen ->
                    Box(Modifier.fillMaxSize().background(Color.Black)) { Text(screen) }
                }
            }
        }
        compose.runOnIdle { destination.value = "settings" }
        compose.mainClock.advanceTimeBy(64)
        compose.onNodeWithText("battle").assertExists()
        compose.onNodeWithText("settings").assertExists()
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithText("battle").assertDoesNotExist()
        compose.onAllNodesWithText("settings").assertCountEquals(1)
    }

    @Test
    fun interruptedBackAndMenuNavigationSettlesOnLatestDestination() {
        val destination = mutableStateOf("battle")
        compose.mainClock.autoAdvance = false
        compose.setContent {
            GameTheme { ScreenTransition(destination.value) { Text(it) } }
        }
        compose.runOnIdle { destination.value = "settings" }
        compose.mainClock.advanceTimeBy(64)
        compose.runOnIdle { destination.value = "battle" }
        compose.mainClock.advanceTimeBy(32)
        compose.runOnIdle { destination.value = "menu" }
        compose.mainClock.advanceTimeBy(400)
        compose.onAllNodesWithText("menu").assertCountEquals(1)
        compose.onNodeWithText("settings").assertDoesNotExist()
        compose.onNodeWithText("battle").assertDoesNotExist()
    }
}
