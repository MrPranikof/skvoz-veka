package ru.skvozveka

import org.junit.Test

class DemoGameTest {
    @Test
    fun allDemoEncountersRequireMultipleHitsAndRulersFitTheirTimer() {
        for (selection in 0 until LAST_STAGE + eraContent.size) {
            val demo = demoGame(selection)
            val ruler = selection >= LAST_STAGE
            check(demo.boss == ruler && demo.lord == ruler)
            val expectedHits = if (ruler) 30 else 4
            var fight = demo
            repeat(expectedHits - 1) {
                fight = fight.tick(333, playing = true).hit(critical = false).first
                check(fight.kills == 0L) { "Demo selection $selection ended too early" }
            }
            fight = fight.tick(333, playing = true).hit(critical = false).first
            check(fight.kills == 1L) { "Demo selection $selection took more than $expectedHits hits" }
            if (ruler) check(fight.bosses == 1L)
        }
    }
}
