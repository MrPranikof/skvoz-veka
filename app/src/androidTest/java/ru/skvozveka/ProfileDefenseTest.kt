package ru.skvozveka

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileDefenseTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun onlyAdministratorCanOpenAndSearchDemo() {
        compose.onNodeWithText("Настройки").performClick()
        compose.onNodeWithText("Профиль").performScrollTo().performClick()
        compose.onNodeWithText("Игрок").assertIsDisplayed()
        compose.onNodeWithText("Демонстрация").assertDoesNotExist()
        val pin = compose.onNode(hasSetTextAction())
        pin.performTextInput("000000")
        compose.onNodeWithText("Войти").performClick()
        compose.onNodeWithText("Неверный PIN").assertIsDisplayed()
        pin.performTextInput("862413")
        compose.onNodeWithText("Войти").performClick()
        compose.onNodeWithText("Администратор").assertIsDisplayed()
        compose.onNodeWithText("Демонстрация").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Этап 100")
        compose.onNodeWithText("Этап 100 ·", substring = true).assertExists()
        compose.onNodeWithText("Этап 1 ·", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Закрыть").performClick()
        compose.onNodeWithText("Профиль").performScrollTo().performClick()
        compose.onNodeWithText("Выйти из профиля").performClick()
        compose.onNodeWithText("Игрок").assertIsDisplayed()
        compose.onNodeWithText("Демонстрация").assertDoesNotExist()
    }
}
