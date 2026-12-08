package ru.skvozveka

import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Captures the game-only states that cannot be reached reliably during a normal screenshot pass. */
@RunWith(AndroidJUnit4::class)
class NativeDesignReviewTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun captureBattleStatesForComparisonWithTheMockups() {
        val stone = Game(stage = 3, wave = 4, defeated = 6, equipped = 1, gold = 1432.0,
            level = 7, xp = 286, arms = List(weapons.size) { if (it == 1) 12 else if (it == 0) 1 else 0 },
            shops = List(businesses.size) { if (it == 0) 12 else 0 })
        val space = Game(stage = 93, wave = 4, equipped = 92, gold = 1e40,
            arms = List(weapons.size) { if (it == 92) 12 else if (it == 0) 1 else 0 })
        val stageEight = stone.copy(stage = 8, equipped = 7,
            arms = stone.arms.mapIndexed { index, level -> if (index == 7) 7 else level })
        val chief = stone.copy(wave = 10, defeated = 10).beginBoss()
        val cases = listOf(
            Frame("05-arsenal", stone, tab = 0),
            Frame("06-camp", stone, tab = 1),
            Frame("07-hero", stone, tab = 2),
            Frame("08-chronicle", stone, tab = 3),
            Frame("09-ready", stone.copy(defeated = 10, farming = true)),
            Frame("10-boss", chief, tab = 0),
            Frame("10-boss-closed", chief),
            Frame("11-welcome", stone, offline = 9216.0),
            Frame("12-weapon", stone.copy(stage = 4), unlocked = true),
            Frame("13-stage8", stageEight, tab = 0),
            Frame("14-space", space, tab = 0),
            Frame("14-space-closed", space),
            Frame("15-copper-warrior", Game(stage = 11)),
            Frame("16-copper-slinger", Game(stage = 11, kills = 1)),
        )
        val frame = mutableStateOf(cases.first())
        compose.setContent {
            GameTheme {
                val current = frame.value
                BattleContent(current.game, PlayerSettings(language = "ru"), current.tab, HitPulse(),
                    offline = current.offline, unlocked = current.unlocked, demo = false, onAction = { _, _ -> })
            }
        }
        val instrument = InstrumentationRegistry.getInstrumentation()
        val output = File(instrument.targetContext.filesDir, "design-review").apply { mkdirs() }
        for (capture in cases) {
            compose.runOnIdle { frame.value = capture }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
            // UiAutomation reads SurfaceFlinger's buffer, which can lag behind Compose idleness.
            android.os.SystemClock.sleep(350)
            val bitmap = checkNotNull(instrument.uiAutomation.takeScreenshot()) { "No screenshot for ${capture.name}" }
            File(output, "${capture.name}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    private data class Frame(
        val name: String,
        val game: Game,
        val tab: Int = -1,
        val offline: Double = 0.0,
        val unlocked: Boolean = false,
    )
}
