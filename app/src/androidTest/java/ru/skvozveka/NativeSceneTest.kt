package ru.skvozveka

import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NativeSceneTest {
    @get:Rule val compose=createComposeRule()
    @Test fun stoneArsenalKeepsTabsAboveCompactPurchasesAndCapturesReference() {
        val game = Game(stage = 3, wave = 4, defeated = 6, equipped = 1, gold = 1432.0,
            level = 7, xp = 286, arms = List(100) { if (it == 1) 12 else if (it == 0) 1 else 0 })
        compose.setContent {
            GameTheme { BattleContent(game, PlayerSettings(), 0, HitPulse(), 0.0, false, false, { _, _ -> }) }
        }
        compose.onNodeWithText("Каменный век").assertIsDisplayed()
        compose.onNodeWithText("Этап 3").assertIsDisplayed()
        compose.onNodeWithText("Дубина").assertIsDisplayed()
        val upgrade = compose.onNodeWithText("Улучшить +1").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val arsenal = compose.onAllNodesWithText("Арсенал").fetchSemanticsNodes()
        check(arsenal.all { it.boundsInRoot.bottom < upgrade.top })
        compose.onNodeWithText("×10").assertIsDisplayed()
        compose.onNodeWithText("Макс").assertIsDisplayed()
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "native-qa").apply { mkdirs() }
        compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
            File(root, "stone-stage3-arsenal.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun stoneCampShowsAuthoredBusinessesAndDispatchesPurchase() {
        val actions = mutableListOf<Pair<String, Int>>()
        val game = Game(stage = 3, gold = 1432.0, shops = List(businesses.size) { if (it == 0) 12 else 0 })
        compose.setContent {
            GameTheme { BattleContent(game, PlayerSettings(), 1, HitPulse(), 0.0, false, false,
                { action, index -> actions += action to index }) }
        }
        compose.onNodeWithText("Собирательство ×12").assertIsDisplayed()
        compose.onNodeWithText("Кремнёвая мастерская").assertIsDisplayed()
        compose.onNodeWithText("Откроется на этапе 4").assertIsDisplayed()
        compose.onNodeWithText("Меновая стоянка").assertIsDisplayed()
        compose.onNodeWithText("Гончарня").assertIsDisplayed()
        compose.onNodeWithText("Колесничный двор").assertDoesNotExist()
        compose.onNodeWithText("Купить ещё").performClick()
        compose.runOnIdle { check(actions == listOf("invest" to 0)) }
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "native-qa").apply { mkdirs() }
        compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
            File(root, "stone-stage3-camp.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun stoneCampCannotPurchaseLockedBusinessesInEnglish() {
        val actions = mutableListOf<Pair<String, Int>>()
        compose.setContent {
            GameTheme { BattleContent(Game(stage = 3, gold = 1e9), PlayerSettings(language = "en"), 1,
                HitPulse(), 0.0, false, false, { action, index -> actions += action to index }) }
        }
        compose.onNodeWithText("Flint workshop").assertIsDisplayed()
        compose.onNodeWithText("Unlocks at stage 4").assertIsDisplayed()
        compose.onNodeWithContentDescription("Buy: Flint workshop").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Buy: Barter camp").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Buy: Pottery").assertIsNotEnabled()
        compose.runOnIdle { check(actions.isEmpty()) }
    }

    @Test fun stoneBossKeepsTimerAndHealthAboveTheScene() {
        val boss = Game(stage = 3, wave = 10, defeated = 10).beginBoss()
        val game = boss.copy(bossMs = 17000, remainingHp = boss.hpMax * .55)
        compose.setContent {
            GameTheme { BattleContent(game, PlayerSettings(language = "en"), -1, HitPulse(),
                0.0, false, false, { _, _ -> }) }
        }
        compose.onNodeWithText("Stage chief").assertIsDisplayed()
        compose.onNodeWithText("0:17").assertIsDisplayed()
        compose.onNodeWithText(game.enemy().nameEn).assertIsDisplayed()
        compose.onNodeWithText("${number(game.hp)} / ${number(game.hpMax)}").assertIsDisplayed()
        compose.onNodeWithContentDescription("Boss").assertIsNotEnabled()
        compose.onNodeWithText("City").assertIsDisplayed()
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "native-qa").apply { mkdirs() }
        compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
            File(root, "stone-stage3-boss.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun laterEraCityStillOffersModernization() {
        val actions = mutableListOf<Pair<String, Int>>()
        val game = Game(stage = 11, gold = 1e9, shops = List(businesses.size) { if (it == 0) 3 else 0 })
        check(game.canModernize(0))
        compose.setContent {
            GameTheme { BattleContent(game, PlayerSettings(language = "en"), 1, HitPulse(), 0.0, false, false,
                { action, index -> actions += action to index }) }
        }
        compose.onNodeWithText("Foraging ×3").assertIsDisplayed()
        compose.onNodeWithText("Modernize", substring = true).assertIsDisplayed().performClick()
        compose.runOnIdle { check(actions == listOf("modernize" to 0)) }
    }

    @Test fun allHundredStagesRenderAndCaptureTenEraKeyframes() {
        val game=mutableStateOf(Game())
        val root=File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,"native-qa").apply{mkdirs()}
        compose.setContent {
            GameTheme {
                BattleContent(game.value,PlayerSettings(language="en"),-1,HitPulse(),0.0,false,false,{_,_->})
            }
        }
        for(stage in 1..100) {
            compose.runOnIdle {
                game.value=Game(stage=stage,equipped=stage-1,gold=weaponCost(stage-1)*20,
                    arms=List(100){if(it<stage)10 else 0})
            }
            compose.onNodeWithText("Stage $stage").assertIsDisplayed()
            compose.onNodeWithContentDescription("Attack opponent").assertIsDisplayed()
            if(stage%10==1) {
                val bitmap=compose.onRoot().captureToImage().asAndroidBitmap()
                File(root,"era-${(stage-1)/10+1}.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            }
        }
        compose.runOnIdle {game.value=game.value.copy(wave=10,defeated=10).beginBoss()}
        compose.onNodeWithText("Ruler").assertIsDisplayed()
        compose.onRoot().captureToImage().asAndroidBitmap().let {bitmap ->
            File(root,"final-ruler.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
        }
    }

    @Test fun bowAndPistolShowFlightAndCopperCampfireMoves() {
        val game = mutableStateOf(Game(stage = 6, equipped = 5))
        val pulse = mutableStateOf(HitPulse())
        val effects = mutableStateOf(0)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val root = File(instrumentation.targetContext.filesDir, "native-qa").apply { mkdirs() }
        fun capture(name: String): Bitmap {
            compose.waitForIdle()
            // The test clock is frozen. Give the renderer time to present the submitted frame.
            Thread.sleep(200)
            val screen = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            val top = screen.height / 5
            return Bitmap.createBitmap(screen, 0, top, screen.width, screen.height * 7 / 10).also { bitmap ->
                File(root, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            GameTheme {
                BattleContent(game.value, PlayerSettings(effects = effects.value, numbers = false), -1,
                    pulse.value, 0.0, false, false, { action, _ ->
                        if (action == "hit") pulse.value = HitPulse(serial = pulse.value.serial + 1)
                    })
            }
        }
        for ((stage, weapon) in listOf(6 to "bow", 73 to "pistol")) {
            compose.runOnIdle { game.value = Game(stage = stage, equipped = stage - 1) }
            compose.mainClock.advanceTimeBy(96)
            val idle = capture("$weapon-idle")
            compose.onNodeWithContentDescription("Атаковать противника").performClick()
            compose.mainClock.advanceTimeBy(if (weapon == "bow") 96 else 48)
            val flight = capture("$weapon-projectile")
            check(!idle.sameAs(flight)) { "$weapon must render a shot even with low effects" }
        }
        compose.runOnIdle {
            game.value = Game(stage = 14, equipped = 13)
            effects.value = 1
        }
        compose.mainClock.advanceTimeBy(1800)
        val fireStart = capture("copper-fire-1")
        compose.mainClock.advanceTimeBy(375)
        check(!fireStart.sameAs(capture("copper-fire-2"))) { "Copper campfire must animate" }
    }
}
