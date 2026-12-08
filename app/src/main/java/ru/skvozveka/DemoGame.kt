package ru.skvozveka

internal fun demoGame(selection: Int): Game {
    val ruler = selection >= LAST_STAGE
    val stage = if (ruler) (selection - LAST_STAGE + 1) * 10 else selection + 1
    val game = Game(
        stage = stage,
        level = 1 + (stage - 1) / 2,
        equipped = stage - 1,
        arms = List(weapons.size) { if (it < stage) 1 else 0 },
    )
    val encounter = if (ruler) game.copy(wave = 10, defeated = 10).beginBoss() else game
    // Scale once when the demo opens. Upgrades can still improve damage during the run.
    val targetHealthInHits = if (ruler) 29.5 else 3.5
    return encounter.copy(encounterHealthScale = targetHealthInHits * encounter.power / encounter.hpMax)
}
