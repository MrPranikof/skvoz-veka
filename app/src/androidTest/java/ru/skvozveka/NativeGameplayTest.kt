package ru.skvozveka

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Content tests and test-APK-only preferences: never read/write the player's history. */
@RunWith(AndroidJUnit4::class)
class NativeGameplayTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun tenModeDisplaysAndBuysOnlyThreeAffordableLevels() {
        val cost = (1..3).sumOf { upgradeCost(0, it) }
        val original = Game(gold = cost)
        val game = mutableStateOf(original)
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                BattleContent(game.value, PlayerSettings(language = "en"), 0, HitPulse(), 0.0, false, false,
                    { name, value ->
                        actions += name to value
                        if (name == "upgrade") game.value = game.value.upgrade(value)
                    })
            }
        }
        compose.onNodeWithText("×10").performClick().assertIsSelected()
        compose.onNodeWithText("Upgrade +3").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf("upgrade" to 10), actions)
            assertEquals(original.upgrade(10), game.value)
            assertEquals(0.0, game.value.gold, 0.0)
        }
    }

    @Test
    fun maxModeStopsAtCapAndDisablesFurtherPurchase() {
        val cap = weaponContent[0].maxLevel
        val original = Game(gold = 10000.0,
            arms = Game().arms.toMutableList().apply { this[0] = cap - 2 })
        val game = mutableStateOf(original)
        compose.setContent {
            GameTheme {
                BattleContent(game.value, PlayerSettings(language = "en"), 0, HitPulse(), 0.0, false, false,
                    { name, value -> if (name == "upgrade") game.value = game.value.upgrade(value) })
            }
        }
        // The final two levels cost more than 10k at the current curve; fund exactly the quote.
        compose.runOnIdle {
            game.value = original.copy(gold = upgradeCost(0, cap - 2) + upgradeCost(0, cap - 1))
        }
        compose.onNodeWithText("Max").performClick().assertIsSelected()
        compose.onNodeWithText("Upgrade +2").performScrollTo().performClick()
        compose.onNodeWithText("Maximum level").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(cap, game.value.arms[0])
            assertEquals(0.0, game.value.gold, 0.0)
        }
    }

    @Test
    fun modeSelectionSurvivesClosingAndOpeningArsenal() {
        val tab = mutableStateOf(0)
        compose.setContent {
            GameTheme {
                BattleContent(Game(gold = 1000.0), PlayerSettings(language = "en"), tab.value,
                    HitPulse(), 0.0, false, false, { _, _ -> })
            }
        }
        compose.onNodeWithText("×10").performClick()
        compose.runOnIdle { tab.value = -1 }
        compose.runOnIdle { tab.value = 0 }
        compose.onNodeWithText("×10").assertIsSelected()
    }

    @Test
    fun firstBossShowsAnnouncementAndOnlyTimeoutEnablesSkull() {
        val boss = Game(defeated = 10).beginBoss()
        val game = mutableStateOf(boss)
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                BattleContent(game.value, PlayerSettings(language = "en"), -1, HitPulse(), 0.0, false, false,
                    { name, value -> actions += name to value }, bossNotice = game.value.boss)
            }
        }
        compose.onNodeWithText("Next up: boss!").assertIsDisplayed()
        compose.onNodeWithContentDescription("Boss").assertIsNotEnabled()
        compose.runOnIdle { game.value = boss.tick(30000, true) }
        compose.onNodeWithText("Next up: boss!").assertDoesNotExist()
        compose.onNodeWithContentDescription("Retry boss").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf("boss" to 0), actions) }
    }

    @Test
    fun firstFailureExplainsRetryAndAllowsDismissOrSkip() {
        val hint = mutableStateOf<TutorialStep?>(TutorialStep.RETRY)
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                BattleContent(Game(defeated = 10, farming = true), PlayerSettings(language = "en"),
                    -1, HitPulse(), 0.0, false, false, { name, value ->
                        actions += name to value
                        if (name == "tutorialClose" || name == "tutorialSkip") hint.value = null
                    }, tutorialHint = hint.value)
            }
        }
        compose.onNodeWithText("No worries!").assertIsDisplayed()
        compose.onNodeWithText("Got it").performClick()
        compose.onNodeWithText("No worries!").assertDoesNotExist()
        compose.runOnIdle { hint.value = TutorialStep.RETRY }
        compose.onNodeWithText("Skip tutorial").performClick()
        compose.runOnIdle { assertEquals(listOf("tutorialClose" to 0, "tutorialSkip" to 0), actions) }
    }

    @Test
    fun tutorialPreferencesPersistSeparatelyAndLeaveGameUntouched() {
        val context = InstrumentationRegistry.getInstrumentation().context // Test APK, not target APK.
        val prefs = context.getSharedPreferences("gameplay_tutorial_contract", Context.MODE_PRIVATE)
        val databaseContext = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "migration-test.db"
        prefs.edit().clear().commit()
        databaseContext.deleteDatabase(databaseName)
        val database = ProfileDatabase(databaseContext, databaseName)
        val storage = GameStorage(prefs, database)
        try {
            val game = Game(stage = 4, gold = 12345.0, kills = 200)
            val before = GameStorage.encode(game).toString()
            val lastSeen = System.currentTimeMillis() - 70_000
            prefs.edit().putString("save", before).putLong("lastSeen", lastSeen).commit()
            assertEquals(game, storage.restore())
            assertEquals(70.0, storage.awaySeconds(lastSeen + 70_000), 0.0)
            storage.save(game.copy(gold = 20000.0))
            assertEquals(20000.0, storage.restore().gold, 0.0)
            storage.save(game)
            val legacy = storage.tutorial(game)
            assertFalse(legacy.needs(TutorialStep.ATTACK))
            assertTrue(legacy.needs(TutorialStep.BOSS))
            assertTrue(legacy.needs(TutorialStep.RETRY))
            val progress = legacy.shown(TutorialStep.BOSS).shown(TutorialStep.RETRY)
            storage.saveTutorial(progress)
            assertEquals(progress, storage.tutorial(game))
            storage.saveTutorial(progress.copy(skipped = true))
            assertTrue(storage.tutorial(game).skipped)
            assertEquals(before, prefs.getString("save", null))
            assertEquals(game, storage.restore())
        } finally {
            database.close()
            databaseContext.deleteDatabase(databaseName)
            prefs.edit().clear().commit()
        }
    }

    @Test
    fun legacyAboveCapRoundTripNeverRemovesPaidLevels() {
        val arms = Game().arms.toMutableList().apply { this[0] = weaponContent[0].maxLevel + 23 }
        val game = Game(arms = arms, gold = 9876.0)
        val restored = GameStorage.decode(GameStorage.encode(game))
        assertEquals(game, restored)
        assertSame(restored, restored.upgrade(UPGRADE_MAX))
    }
}
