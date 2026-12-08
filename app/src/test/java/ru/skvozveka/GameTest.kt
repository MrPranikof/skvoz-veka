package ru.skvozveka

import kotlin.math.abs
import kotlin.math.max
import org.junit.Test

class GameTest {
    @Test
    fun firstBossStartsAutomaticallyAndTimeoutAllowsManualRematch() {
        var game = Game()
        check(game.beginBoss() == game)
        repeat(39) { game = game.hit(false).first }
        check(!game.boss && game.defeated == 9)
        game = game.hit(false).first
        check(game.boss && !game.farming && game.defeated == 10 && game.gold == 30.0)
        near(game.hp, game.hpMax) // The tenth killing blow never carries into the boss.
        check(game.beginBoss() == game) // Repeated calls must not reset its timer/HP.
        val paused = game.tick(12_000, false)
        check(paused.bossMs == 30_000L && paused.hp == game.hp)
        game = game.tick(30_000, true)
        check(!game.boss && game.farming && game.wave == 1 && game.defeated == 10)
        repeat(4) { game = game.hit(false).first }
        check(game.defeated == 10 && game.kills == 11L && !game.boss)
        check(game.beginBoss().bossMs == 30_000L)
        check(game.equip(1) == game)
    }

    @Test
    fun allRulersAndChiefsHaveCorrectHealthTimersAndMetadata() {
        for (stage in 1..LAST_STAGE) {
            val ready = Game(stage = stage, wave = 10, defeated = 10)
            val chief = ready.beginBoss()
            val ruler = stage % 10 == 0
            check(chief.lord == ruler && chief.chief && chief.boss)
            val baseHealth = enemyHp(chief.waveIndex)
            val bossHealthScale = kotlin.math.sqrt(ready.normalHpMax / baseHealth).coerceAtMost(2.0)
            val seconds = if (ruler) 45L else 30L + kotlin.math.round(15 * (bossHealthScale - 1)).toLong()
            check(chief.bossMs == seconds * 1000)
            near(chief.hpMax, max(ready.hpMax * 1.25, baseHealth * bossHealthScale * if (ruler) 30 else 12))
            check(chief.enemy() in if (ruler) listOf(eraContent[chief.era].ruler) else eraContent[chief.era].chiefs)
            val perks = List(talents.size) { if (it == 4) 15 else 0 }
            check(ready.copy(perks = perks).beginBoss().bossMs == chief.bossMs + 15_000)
        }
        val ordinary = Game(stage = 70, wave = 9, defeated = 10).beginBoss()
        near(ordinary.hpMax, enemyHp(ordinary.waveIndex) * 8)
        check(!ordinary.lord && !ordinary.chief && ordinary.bossMs == 30_000L)
    }

    @Test
    fun freshBossHasMoreHealthThanRegularEnemyOnEveryWave() {
        for (stage in 1..LAST_STAGE) for (wave in 1..10) {
            val ready = Game(stage = stage, wave = wave, defeated = 10)
            val boss = ready.beginBoss()
            check(boss.hp == boss.hpMax && boss.hpMax > ready.hpMax) {
                "Boss must have more health at stage $stage, wave $wave"
            }
        }
    }

    @Test
    fun economyAppliesOfflineCapMilestonesAndModernization() {
        val town = Game(stage = 11, gold = MODERN_COST * 3).invest(0)
        check(town.income > 0)
        near(town.offline(20_000.0), town.income * 14_400)
        near(town.offline(-100.0), 0.0)
        near(town.modernize(0).income, town.income * 1000)
        check(Game(level = 5).learn(5).perks[5] == 1)
        val longWatch = town.copy(perks = List(talents.size) { if (it == 6) 8 else 0 })
        near(longWatch.offline(1e9), longWatch.income * 43_200)
        near(town.tick(2_000, false).gold - town.gold, town.income * 2)
        for (count in listOf(1, 24, 25, 49, 50, 99, 100)) {
            val shops = List(businesses.size) { if (it == 0) count else 0 }
            val game = Game(shops = shops)
            val multiplier = when { count >= 100 -> 8; count >= 50 -> 4; count >= 25 -> 2; else -> 1 }
            near(game.revenue(0), businessBase(0) / 200 * count * multiplier)
        }
    }

    @Test
    fun allBusinessUnlocksModernizationsAndLegacyFlagsWork() {
        for (index in businesses.indices) {
            val business = businesses[index]
            val before = Game(stage = business.unlock - 1, gold = 1e60)
            if (business.unlock > 1) check(before.invest(index) == before)
            var game = before.copy(stage = business.unlock).invest(index)
            check(game.shops[index] == 1 && game.modernLevel(index) == 0)
            check(game.businessName(index) == business.forms.first())
            check(!game.canModernize(index) && game.modernize(index) == game)
            for (era in business.unlockEra + 1..9) {
                game = game.copy(stage = era * 10 + 1)
                val previous = game.modernLevel(index)
                val available = previous < business.forms.lastIndex
                check(game.canModernize(index) == available)
                if (!available) {
                    check(game.modernize(index) == game)
                    continue
                }
                val cost = 200 * reward((business.unlockEra + previous + 1) * 100)
                near(game.modernizationCost(index), cost)
                val poor = game.copy(gold = cost / 2)
                check(poor.canModernize(index) && poor.modernize(index) == poor)
                val rich = game.copy(gold = cost * 2)
                val upgraded = rich.modernize(index)
                check(upgraded.modernLevel(index) == previous + 1 && upgraded.modern[index])
                check(upgraded.businessName(index) == business.forms[previous + 1])
                near(upgraded.gold, cost)
                near(upgraded.revenue(index), game.revenue(index) * 1000)
                check(!upgraded.canModernize(index))
                game = upgraded.copy(gold = 1e60)
            }
        }
        val v1 = Game(stage = 21, modern = listOf(true, false, true, true))
        check(v1.modernLevels.size == 12 && v1.modernLevel(0) == 1 && v1.modernLevel(1) == 0)
        check(v1.modernLevel(3) == 1 && v1.businessName(3) == "Зернохранилище")
        check(v1.modernLevel(11) == 0)
        var late = Game(stage = 91, gold = 1e60).invest(0)
        repeat(9) {
            check(late.canModernize(0))
            late = late.modernize(0)
        }
        check(late.modernLevels[0] == 9 && !late.canModernize(0))
        check(late.businessName(0) == "Гидропонная ферма")
        check(late.modernize(0) == late)
    }

    @Test
    fun everyCampaignFormulaStaysFinite() {
        for (stage in 1..LAST_STAGE) {
            for (wave in 1..10) {
                val index = 10 * (stage - 1) + wave - 1
                finitePositive(enemyHp(index), reward(index))
                val boss = Game(stage = stage, wave = wave, defeated = 10).beginBoss()
                finitePositive(boss.hpMax, boss.hp, boss.power)
            }
            for (level in listOf(1, 10, 25, 50, 100, 250)) {
                finitePositive(weaponCost(stage - 1), upgradeCost(stage - 1, level), weaponPower(stage - 1, level))
            }
            val game = Game(stage = stage, shops = List(businesses.size) { 100 },
                modernLevels = businesses.indices.map { Game(stage = stage).maxModernLevel(it) })
            finitePositive(game.income, game.offline(43_200.0))
            for (index in businesses.indices) finitePositive(game.revenue(index), game.shopCost(index), game.modernizationCost(index))
        }
    }

    @Test
    fun sixTapsPerSecondSimulates100StagesAnd1000AutomaticBosses() {
        var game = Game()
        var taps = 0
        var calls = 0
        var previousStage = 1
        var maxBosses = 0L
        val reached = mutableSetOf(1)
        println("Этап 1: 0.0 мин.")
        while (game.endless == 0 && taps < 1_000_000) {
            if (game.equipped < game.stage - 1) game = game.equip(game.stage - 1)
            if (game.arms[game.equipped] < 25) game = game.upgrade(1)
            if (taps % 6 == 0) game = investGreedily(game)
            if (game.farming && !game.boss) {
                game = game.beginBoss()
                calls++
            }
            game = game.hit(false).first.tick(167, true)
            taps++
            check(game.gold.isFinite() && game.gold >= 0 && game.hp.isFinite())
            finitePositive(game.power, game.hpMax)
            check(game.bosses >= maxBosses)
            maxBosses = game.bosses
            if (game.stage > previousStage) {
                check(game.stage == previousStage + 1)
                reached += game.stage
                println("Этап ${game.stage}: ${taps * 167 / 60_000.0} мин.")
                previousStage = game.stage
            }
            if (game.stage < LAST_STAGE) check(game.endless == 0)
        }
        check(reached.size == 100) { "Reached only stage ${game.stage} after $taps taps" }
        check(game.stage == 100 && game.endless == 1 && game.bosses == 1000L)
        check(game.kills >= 11_000L)
        check(game.arms.indices.all { game.arms[it] <= weaponContent[it].maxLevel })
        println("100 этапов / 1000 боссов: ${taps * 167 / 60_000.0} мин.; повторных вызовов $calls; убийств ${game.kills}")
        // Existing endless guard continues at the new content boundary; no prestige is invented.
        check(!game.lord && !game.boss)
        val nextBoss = game.copy(defeated = 10, farming = true).beginBoss()
        check(nextBoss.bossMs == 30_000L && nextBoss.waveIndex == 1000)
    }

    private fun investGreedily(initial: Game): Game {
        var game = initial
        businesses.indices.filter { game.canModernize(it) }.sortedBy { game.modernizationCost(it) }.forEach {
            game = game.modernize(it)
        }
        // Buy the affordable line with the best marginal income / price (400 s payback ceiling).
        val best = businesses.indices.filter { game.stage >= businesses[it].unlock && game.gold >= game.shopCost(it) }
            .maxByOrNull { index ->
                val bought = game.invest(index)
                (bought.income - game.income) / game.shopCost(index)
            }
        if (best != null) {
            val bought = game.invest(best)
            if ((bought.income - game.income) / game.shopCost(best) >= 1.0 / 400) game = bought
        }
        return game
    }

    private fun near(actual: Double, expected: Double) {
        check(abs(actual - expected) <= max(1e-9, abs(expected) * 1e-12)) { "$actual != $expected" }
    }

    private fun finitePositive(vararg values: Double) {
        check(values.all { it.isFinite() && it > 0 }) { "Non-finite or nonpositive: ${values.toList()}" }
    }
}
