package ru.skvozveka

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.content.res.ResourcesCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Native content contracts, real Android JSON migration and vector inflation.
 * Uses the Compose test host, never MainActivity: no real notification permission
 * request, reminder scheduling, progress saves or audio playback is performed.
 */
@RunWith(AndroidJUnit4::class)
class NativeUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun russianMenuShowsLocalizedLabelsAndEmitsPlay() {
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                MenuContent(Game(stage = 3), PlayerSettings(language = "ru"),
                    onAction = { name, value -> actions += name to value })
            }
        }
        compose.onNodeWithText("СКВОЗЬ").assertExists()
        compose.onNodeWithText("ВЕКА").assertExists()
        compose.onAllNodesWithText("Играть").assertCountEquals(1)
        compose.onAllNodesWithText("Настройки").assertCountEquals(1)
        compose.onAllNodesWithText("Выход").assertCountEquals(1)
        compose.onNodeWithText("Каменный век · этап 3").assertExists()
        compose.onNodeWithText("Play").assertDoesNotExist()
        compose.onNodeWithText("Играть").performScrollTo().assertIsDisplayed().performClick()
        assertActions(actions, "play" to 0)
    }

    @Test
    fun englishMenuShowsLocalizedLabelsAndEmitsSettings() {
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                MenuContent(Game(stage = 21), PlayerSettings(language = "en"),
                    onAction = { name, value -> actions += name to value })
            }
        }
        compose.onNodeWithText("THROUGH").assertExists()
        compose.onNodeWithText("THE AGES").assertExists()
        compose.onAllNodesWithText("Play").assertCountEquals(1)
        compose.onAllNodesWithText("Settings").assertCountEquals(1)
        compose.onAllNodesWithText("Exit").assertCountEquals(1)
        compose.onNodeWithText("Bronze Age · stage 21").assertExists()
        compose.onNodeWithText("Играть").assertDoesNotExist()
        compose.onNodeWithText("Settings").performScrollTo().assertIsDisplayed().performClick()
        assertActions(actions, "settings" to 0)
    }

    @Test
    fun languageDialogEmitsEnglishChoice() {
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                SettingsContent(PlayerSettings(language = "ru"), returnsToBattle = false,
                    onAction = { name, value -> actions += name to value })
            }
        }
        compose.onNodeWithText("Язык").performScrollTo().performClick()
        compose.onNodeWithText("English").assertIsDisplayed().performClick()
        assertActions(actions, "language" to 1)
        compose.onNodeWithText("English").assertDoesNotExist()
    }

    @Test
    fun notificationsToggleEmitsIntentAndRemainsControlledByOwner() {
        val actions = mutableListOf<Pair<String, Int>>()
        val settings = mutableStateOf(PlayerSettings(language = "en", notifications = false))
        compose.setContent {
            GameTheme {
                SettingsContent(settings.value, returnsToBattle = false,
                    onAction = { name, value -> actions += name to value })
            }
        }
        val toggle = compose.onNode(hasText("Notifications") and isToggleable())
        toggle.performScrollTo().assertIsOff().performClick()
        assertActions(actions, "notifications" to 0)
        // A content-only callback must not pretend Android granted permission.
        toggle.assertIsOff()
        compose.runOnIdle { settings.value = settings.value.copy(notifications = true) }
        toggle.assertIsOn()
    }

    @Test
    fun effectsHighEmitsIndexTwoAndReflectsOwnerState() {
        val actions = mutableListOf<Pair<String, Int>>()
        val settings = mutableStateOf(PlayerSettings(language = "en", effects = 1))
        compose.setContent {
            GameTheme {
                SettingsContent(settings.value, returnsToBattle = false,
                    onAction = { name, value -> actions += name to value })
            }
        }
        compose.onNodeWithText("High").performScrollTo().assertIsNotSelected().performClick()
        assertActions(actions, "effects" to 2)
        compose.runOnIdle { settings.value = settings.value.copy(effects = 2) }
        compose.onNodeWithText("High").assertIsSelected()
        compose.onNodeWithText("Normal").assertIsNotSelected()
    }

    @Test
    fun settingsBackEmitsBackWithoutChangingSavedGame() {
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                SettingsContent(PlayerSettings(language = "ru"), returnsToBattle = true,
                    onAction = { name, value -> actions += name to value })
            }
        }
        compose.onNodeWithText("В меню").assertIsDisplayed()
        compose.onNodeWithContentDescription("Назад").performClick()
        assertActions(actions, "back" to 0)
    }

    @Test
    fun resetRequiresExplicitDialogConfirmation() {
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                SettingsContent(PlayerSettings(language = "en"), returnsToBattle = false,
                    onAction = { name, value -> actions += name to value })
            }
        }
        compose.onNodeWithText("Reset progress").performScrollTo().performClick()
        compose.onNodeWithText("Start over?").assertIsDisplayed()
        assertActions(actions)
        compose.onNodeWithText("Reset").performClick()
        assertActions(actions, "reset" to 0)
        compose.onNodeWithText("Start over?").assertDoesNotExist()
    }

    @Test
    fun russianBattleContainsExactlyFourLocalizedTabs() {
        compose.setContent {
            GameTheme {
                BattleContent(game = Game(), settings = PlayerSettings(language = "ru"),
                    tab = -1, hit = HitPulse(), offline = 0.0, unlocked = false, demo = false,
                    onAction = { _, _ -> })
            }
        }
        listOf("Арсенал", "Стоянка", "Герой", "Летопись").forEach { label ->
            compose.onAllNodesWithText(label).assertCountEquals(1)
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        compose.onNodeWithText("Этап 1").assertIsDisplayed()
        compose.onNodeWithText("Arsenal").assertDoesNotExist()
    }

    @Test
    fun englishBattleTabsEmitTheirStableIndices() {
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                BattleContent(game = Game(), settings = PlayerSettings(language = "en"),
                    tab = -1, hit = HitPulse(), offline = 0.0, unlocked = false, demo = false,
                    onAction = { name, value -> actions += name to value })
            }
        }
        listOf("Arsenal", "City", "Hero", "Chronicle").forEachIndexed { index, label ->
            compose.onAllNodesWithText(label).assertCountEquals(1)
            compose.onNodeWithText(label).assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals("tab" to index, actions.last()) }
        }
        assertActions(actions, "tab" to 0, "tab" to 1, "tab" to 2, "tab" to 3)
    }

    @Test
    fun battleSceneEmitsOneHitPerTouchAndSupportsAccessibilityClick() {
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme {
                BattleContent(game = Game(), settings = PlayerSettings(language = "en"),
                    tab = -1, hit = HitPulse(), offline = 0.0, unlocked = false, demo = false,
                    onAction = { name, value -> actions += name to value })
            }
        }
        val scene = compose.onNodeWithContentDescription("Attack opponent")
        scene.assertIsDisplayed().performTouchInput {
            // Below the HUD, above the tab bar; exercise the real pointer path.
            click(Offset(center.x, height * .70f))
        }
        assertActions(actions, "hit" to 0)
        scene.performClick()
        assertActions(actions, "hit" to 0, "hit" to 0)
        // Closing an open panel before damage is MainActivity policy, not a
        // promise of the stateless BattleContent callback tested here.
    }

    @Test
    fun versionOneCompletedCopperSaveMigratesIntoStageTwentyOne() {
        val legacy = JSONObject().put("version", 1).put("stage", 20)
            .put("wave", 10).put("defeated", 10).put("endless", 3)
            .put("hp", 12.5).put("bossMs", 45_000L).put("farming", true)
            .put("gold", 12345.5).put("kills", 4321L)
        val restored = GameStorage.decode(legacy)
        assertEquals(21, restored.stage)
        assertEquals(1, restored.wave)
        assertEquals(0, restored.defeated)
        assertEquals(0, restored.endless)
        assertEquals(0L, restored.bossMs)
        assertEquals(-1.0, restored.remainingHp, 0.0)
        assertFalse(restored.farming)
        assertEquals(12345.5, restored.gold, 0.0)
        assertEquals(4321L, restored.kills)
    }

    @Test
    fun versionOneShortArraysExtendAndBooleanModernizationBecomesLevelOne() {
        val oldArms = List(20) { it + 1 }
        val oldShops = listOf(5, 4, 3, 2)
        val legacy = JSONObject().put("version", 1).put("stage", 20)
            .put("equipped", 19).put("arms", JSONArray(oldArms))
            .put("shops", JSONArray(oldShops))
            .put("modern", JSONArray(listOf(true, false, true, true)))
        val restored = GameStorage.decode(legacy)
        assertEquals(100, restored.arms.size)
        assertEquals(oldArms, restored.arms.take(20))
        assertTrue(restored.arms.drop(20).all { it == 0 })
        assertEquals(19, restored.equipped)
        assertEquals(12, restored.shops.size)
        assertEquals(oldShops, restored.shops.take(4))
        assertTrue(restored.shops.drop(4).all { it == 0 })
        assertEquals(12, restored.modernLevels.size)
        assertEquals(listOf(1, 0, 1, 1), restored.modernLevels.take(4))
        assertTrue(restored.modernLevels.drop(4).all { it == 0 })
        assertEquals(restored.modernLevels.map { it > 0 }, restored.modern)
    }

    @Test
    fun versionTwoJsonRoundTripPreservesModernLevelsAndEndlessProgress() {
        val modern = businesses.map { minOf(3, it.forms.lastIndex) }
        val original = Game(stage = 100, wave = 10, defeated = 4, remainingHp = 1234.5,
            bossMs = 5432L, farming = false, endless = 7, gold = 1e18, xp = 999L, level = 61,
            equipped = 99, arms = List(100) { 2 + it % 7 }, shops = List(12) { it + 2 },
            modern = modern.map { it > 0 }, modernLevels = modern,
            perks = List(talents.size) { minOf(it + 1, talents[it].limit) },
            kills = 123456L, bosses = 123L, highest = 1e15)
        val encoded = GameStorage.encode(original)
        assertEquals(2, encoded.getInt("version"))
        val restored = GameStorage.decode(JSONObject(encoded.toString()))
        assertEquals(original, restored)
        assertEquals(modern, restored.modernLevels)
        assertEquals(7, restored.endless)
    }

    @Test
    fun corruptedNumbersAreFiniteAndBoundsAreClamped() {
        // Android JSONObject rejects non-finite numeric literals. String fields
        // emulate corrupted/older serialized values reaching optDouble().
        val broken = JSONObject().put("version", 2).put("stage", 1000).put("wave", -8)
            .put("defeated", 98).put("endless", -10).put("bossMs", Long.MAX_VALUE)
            .put("gold", "Infinity").put("hp", "NaN").put("highest", "-Infinity")
            .put("level", -5).put("xp", -10L).put("kills", -55L).put("bosses", -1L)
            .put("equipped", 999).put("arms", JSONArray(listOf(-8, -3)))
            .put("shops", JSONArray(listOf(-11)))
            .put("modernLevels", JSONArray(List(12) { Int.MAX_VALUE }))
            .put("perks", JSONArray(List(talents.size) { Int.MAX_VALUE }))
        val restored = GameStorage.decode(broken)
        assertEquals(100, restored.stage)
        assertEquals(1, restored.wave)
        assertEquals(10, restored.defeated)
        assertEquals(0, restored.endless)
        assertEquals(60_000L, restored.bossMs)
        assertEquals(1, restored.level)
        assertEquals(0L, restored.xp)
        assertEquals(0L, restored.kills)
        assertEquals(0L, restored.bosses)
        assertEquals(0.0, restored.gold, 0.0)
        assertEquals(-1.0, restored.remainingHp, 0.0)
        assertEquals(0.0, restored.highest, 0.0)
        assertTrue(listOf(restored.gold, restored.remainingHp, restored.highest).all { it.isFinite() })
        assertEquals(0, restored.equipped)
        assertEquals(1, restored.arms.first())
        assertTrue(restored.arms.drop(1).all { it == 0 })
        assertTrue(restored.shops.all { it == 0 })
        assertEquals(businesses.map { it.forms.lastIndex }, restored.modernLevels)
        assertEquals(talents.map { it.limit }, restored.perks)
    }

    @Test
    fun everyContentVectorResolvesInflatesAndRendersWithoutFallback() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resources = context.resources
        assertEquals(100, weaponContent.size)
        assertEquals(10, eraContent.size)
        val referenced = buildList {
            weaponContent.forEach { weapon ->
                add("weapon ${weapon.id}" to weapon.artId)
                add("weapon icon ${weapon.id}" to weapon.iconArtId)
            }
            eraContent.forEach { era ->
                (era.enemies + era.chiefs + era.ruler).forEach { foe ->
                    add("${era.id} enemy ${foe.id}" to foe.artId)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pixels = IntArray(96 * 96)
        try {
            referenced.forEach { (owner, art) ->
                // The production resolver uses art_ resources. Do not allow its
                // wolf/stick fallback to hide an incomplete content package.
                val name = "art_$art"
                val id = resources.getIdentifier(name, "drawable", context.packageName)
                assertTrue("Missing $name ($owner)", id != 0)
                val drawable = ResourcesCompat.getDrawable(resources, id, context.theme)
                assertNotNull("Cannot inflate $name ($owner)", drawable)
                bitmap.eraseColor(Color.TRANSPARENT)
                drawable!!.setBounds(0, 0, 96, 96)
                drawable.draw(canvas)
                bitmap.getPixels(pixels, 0, 96, 0, 0, 96, 96)
                assertTrue("Empty rendered vector $name ($owner)", pixels.any { Color.alpha(it) > 0 })
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun assertActions(actions: List<Pair<String, Int>>, vararg expected: Pair<String, Int>) {
        compose.runOnIdle { assertEquals(expected.toList(), actions.toList()) }
    }
}
