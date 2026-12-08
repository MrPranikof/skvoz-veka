package ru.skvozveka

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountProfileUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun guestCanRegisterAndSignBackInAsPlayer() {
        val login = "qa_${System.currentTimeMillis()}"
        val password = "test-user-password"
        compose.onNodeWithText("Настройки").performClick()
        compose.onNodeWithText("Профиль").performScrollTo().performClick()
        compose.onNodeWithText("Гость").assertIsDisplayed()
        compose.onNodeWithText("Регистрация").performScrollTo().performClick()
        fill(login, password)
        compose.onNodeWithText("Создать аккаунт").performScrollTo().performClick()
        awaitText("Игрок")
        compose.onNodeWithText("Демонстрация").assertDoesNotExist()
        compose.onNodeWithText("Выйти из профиля").performClick()
        compose.onNodeWithText("Гость").assertIsDisplayed()
        fill(login, "wrong-password")
        compose.onNodeWithText("Войти").performScrollTo().performClick()
        awaitText("Неверный логин или пароль.")
        compose.onAllNodes(hasSetTextAction())[1].performTextReplacement(password)
        compose.onNodeWithText("Войти").performScrollTo().performClick()
        awaitText("Игрок")
        compose.onNodeWithText(login).assertIsDisplayed()
        compose.onNodeWithText("Выйти из профиля").performClick()
    }

    @Test
    fun builtInAdministratorOpensDemo() {
        compose.onNodeWithText("Настройки").performClick()
        compose.onNodeWithText("Профиль").performScrollTo().performClick()
        compose.onNodeWithText("Настроить администратора").assertDoesNotExist()
        fill("admin", "admin")
        compose.onNodeWithText("Войти").performScrollTo().performClick()
        awaitText("Администратор")
        compose.onNodeWithText("Демонстрация").performClick()
        awaitText("Вернуться к сохранению")
        compose.onNodeWithText("Закрыть").performClick()
        compose.onNodeWithText("Профиль").performScrollTo().performClick()
        compose.onNodeWithText("Выйти из профиля").performClick()
    }

    private fun fill(login: String, password: String) {
        compose.onAllNodes(hasSetTextAction())[0].performTextInput(login)
        compose.onAllNodes(hasSetTextAction())[1].performTextInput(password)
    }

    private fun awaitText(label: String) {
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
