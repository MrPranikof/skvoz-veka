package ru.skvozveka

import kotlin.math.max
import kotlin.random.Random

/** Test-only policy. All earnings, unlocks, purchases and combat use production Game. */
internal enum class EconomyPurchasePolicy {
    /** Existing minimum-sufficient damage policy, kept as the comparison control. */
    CONTROL,
    /** Continues selecting the best legal weapon gain instead of stopping at target TTK. */
    AGGRESSIVE,
    /** Buys and equips each newly unlocked weapon in order, then upgrades that weapon. */
    SEQUENTIAL_EVERY_WEAPON,
    /** Repeatedly selects Max on the equipped weapon, without buying a different weapon. */
    BULK_CURRENT_WEAPON,
}

internal data class EconomyScenario(
    val name: String,
    val tapsPerSecond: Int = 6,
    val balance: BalanceConfig = defaultBalance,
    val cityBudget: Double = .35,
    val cityPaybackSeconds: Double = 400.0,
    val purchasePolicy: EconomyPurchasePolicy = EconomyPurchasePolicy.CONTROL,
    val learnTalents: Boolean = false,
    val seed: Int = 17,
    val lastStage: Int = LAST_STAGE,
    val maxSteps: Int = 1_000_000,
    val offlineAtStage: Int? = null,
    val offlineSeconds: Double = 0.0,
    val targetBossSeconds: Double = 12.0,
    val weaponPurchasesFromStage: Int = 1,
)

/** First legal acquisition of a weapon during an earned scenario. Starter weapon 1 is excluded. */
internal data class EconomyWeaponTransition(
    val weaponIndex: Int, val stage: Int, val wave: Int, val milliseconds: Long,
    val goldBefore: Double, val purchaseCost: Double, val level: Int, val cap: Int,
)

internal data class EconomyWave(
    val stage: Int, val wave: Int, val milliseconds: Long, val bossMilliseconds: Long,
    val combatGold: Double, val passiveGold: Double, val offlineGold: Double,
    val weaponSpent: Double, val citySpent: Double, val cityReserved: Double,
    val cityPaybackMilliseconds: Long?, val retries: Int,
    val build: Game, val ending: Game,
    val normalHits: Int, val normalKills: Int, val farmingMilliseconds: Long,
    val winningBossMilliseconds: Long,
)

internal data class EconomyRun(
    val ending: Game, val waves: List<EconomyWave>, val steps: Int, val milliseconds: Long,
    val normalHits: Int, val bossHits: Int, val retries: Int,
    val weaponTransitions: List<EconomyWeaponTransition>,
    val cityPaybackMilliseconds: Long?,
) {
    val completed get() = ending.endless > 0
}

internal object EconomyScenarioRunner {
    fun elapsedMillis(steps: Int, taps: Int): Long = steps * 1000L / taps

    fun run(scenario: EconomyScenario, initial: Game = Game(balance = scenario.balance)): EconomyRun {
        require(scenario.tapsPerSecond in 1..12)
        require(scenario.cityBudget in 0.0..1.0)
        require(scenario.cityPaybackSeconds.isFinite() && scenario.cityPaybackSeconds > 0)
        require(scenario.targetBossSeconds.isFinite() && scenario.targetBossSeconds > 0)
        require(initial.balance == scenario.balance)
        val random = Random(scenario.seed)
        var game = initial
        var steps = 0
        var waveMs = 0L
        var bossMs = 0L
        var attemptMs = 0L
        var farmingMs = 0L
        var waveNormalHits = 0
        var waveNormalKills = 0
        var normalHits = 0
        var bossHits = 0
        var retries = 0
        var waveRetries = 0
        var combat = 0.0
        var passive = 0.0
        var offline = 0.0
        var weaponSpent = 0.0
        var citySpent = 0.0
        var cityReserved = 0.0
        var totalCitySpent = 0.0
        var passiveSinceFirstCityPurchase = 0.0
        var cityPaybackMilliseconds: Long? = null
        var offlineTaken = false
        var build: Game? = if (game.boss) game else null
        val rows = mutableListOf<EconomyWave>()
        val weaponTransitions = mutableListOf<EconomyWeaponTransition>()
        while (game.endless == 0 && game.stage <= scenario.lastStage && steps < scenario.maxSteps) {
            val stepMs = elapsedMillis(steps + 1, scenario.tapsPerSecond) - elapsedMillis(steps, scenario.tapsPerSecond)
            if (!offlineTaken && scenario.offlineAtStage != null && game.stage >= scenario.offlineAtStage) {
                val earned = game.offline(scenario.offlineSeconds)
                game = game.copy(gold = game.gold + earned)
                offline += earned
                offlineTaken = true
            }
            val bulkOnEntry = scenario.purchasePolicy == EconomyPurchasePolicy.BULK_CURRENT_WEAPON && waveMs == 0L && game.wave == 1
            if (steps % scenario.tapsPerSecond == 0 || bulkOnEntry) {
                if (scenario.learnTalents) game = spendEarnedPoints(game)
                val beforePurchases = game
                // Non-control policies reserve this cash before weapon spending, then give it to city decisions.
                val reservation = if (scenario.purchasePolicy == EconomyPurchasePolicy.CONTROL) 0.0
                else game.gold * scenario.cityBudget
                cityReserved = max(cityReserved, reservation)
                if (game.stage >= scenario.weaponPurchasesFromStage) {
                    game = buyWeapon(game, scenario, reservation)
                }
                weaponSpent += beforePurchases.gold - game.gold
                beforePurchases.arms.indices.filter { beforePurchases.arms[it] == 0 && game.arms[it] > 0 }.forEach { index ->
                    weaponTransitions += EconomyWeaponTransition(index, game.stage, game.wave,
                        elapsedMillis(steps, scenario.tapsPerSecond), beforePurchases.gold,
                        beforePurchases.gold - game.gold, game.arms[index], game.weaponLevelCap(index))
                }
                if (scenario.cityBudget > 0) {
                    val beforeCity = game.gold
                    val cityLimit = if (scenario.purchasePolicy == EconomyPurchasePolicy.CONTROL) game.gold * scenario.cityBudget else reservation
                    game = buyCity(game, cityLimit, scenario.cityPaybackSeconds)
                    val spent = beforeCity - game.gold
                    citySpent += spent
                    totalCitySpent += spent
                }
            }
            if (game.farming && !game.boss) {
                val retry = game.beginBoss()
                // A voluntary retry only when the legally earned build can plausibly win.
                val dps = expectedDps(game, scenario.tapsPerSecond)
                if (dps * retry.bossMs / 1000 >= retry.hpMax * 1.1) {
                    game = retry
                    build = retry
                    attemptMs = 0L
                    retries++; waveRetries++
                }
            }
            if (game.boss && build == null) build = game
            val before = game
            if (game.boss) { bossHits++; bossMs += stepMs; attemptMs += stepMs }
            else { normalHits++; waveNormalHits++ }
            if (game.farming && !game.boss) farmingMs += stepMs
            val afterHit = game.hit(random.nextDouble() < game.perks[0] * .01).first
            combat += afterHit.gold - game.gold
            if (!game.boss && afterHit.boss && build == null) build = afterHit
            // Separate actual business income from a possible militia kill in tick.
            val expectedPassive = afterHit.income * stepMs / 1000
            game = afterHit.tick(stepMs, true)
            passive += expectedPassive
            if (totalCitySpent > 0) passiveSinceFirstCityPurchase += expectedPassive
            if (cityPaybackMilliseconds == null && totalCitySpent > 0 && passiveSinceFirstCityPurchase >= totalCitySpent) {
                cityPaybackMilliseconds = elapsedMillis(steps + 1, scenario.tapsPerSecond)
            }
            combat += max(0.0, game.gold - afterHit.gold - expectedPassive)
            if (!afterHit.boss && game.boss && build == null) build = game
            waveNormalKills += ((game.kills - before.kills) - (game.bosses - before.bosses)).toInt()
            steps++; waveMs += stepMs
            check(game.gold.isFinite() && game.gold >= 0 && game.hp.isFinite())
            check(game.points >= 0) { "Scenario spent unearned talent points" }
            if (game.bosses > before.bosses) {
                rows += EconomyWave(before.stage, before.wave, waveMs, bossMs,
                    combat, passive, offline, weaponSpent, citySpent, cityReserved, cityPaybackMilliseconds,
                    waveRetries, checkNotNull(build), game, waveNormalHits, waveNormalKills, farmingMs, attemptMs)
                waveMs = 0L; bossMs = 0L; attemptMs = 0L; farmingMs = 0L; waveRetries = 0
                waveNormalHits = 0; waveNormalKills = 0
                combat = 0.0; passive = 0.0; offline = 0.0; weaponSpent = 0.0; citySpent = 0.0; cityReserved = 0.0
                build = null
            }
        }
        return EconomyRun(game, rows, steps, elapsedMillis(steps, scenario.tapsPerSecond), normalHits, bossHits,
            retries, weaponTransitions, cityPaybackMilliseconds)
    }

    fun expectedDps(game: Game, taps: Int): Double = game.power *
        (taps * (1 + game.perks[0] * .01 * (1 + game.perks[1] * .2)) + game.perks[5] * .01)

    private fun spendEarnedPoints(initial: Game): Game {
        var game = initial
        // Prefer meaningful damage/income, but never manufacture levels or points.
        val order = intArrayOf(0, 1, 3, 5, 2, 4, 6)
        while (game.points > 0) {
            val available = order.filter { game.perks[it] < talents[it].limit }
            if (available.isEmpty()) break
            val next = available.minBy { game.perks[it] }
            game = game.learn(next)
        }
        return game
    }

    private fun buyWeapon(game: Game, scenario: EconomyScenario, reservedGold: Double): Game = when (scenario.purchasePolicy) {
        EconomyPurchasePolicy.CONTROL -> buyMinimumWeapon(game, scenario.tapsPerSecond, scenario.targetBossSeconds, 0.0)
        EconomyPurchasePolicy.AGGRESSIVE -> buyBestWeaponGain(game, reservedGold)
        EconomyPurchasePolicy.SEQUENTIAL_EVERY_WEAPON -> buySequentialWeapon(game, reservedGold)
        EconomyPurchasePolicy.BULK_CURRENT_WEAPON -> {
            val upgrade = game.copy(gold = game.gold - reservedGold).upgrade(UPGRADE_MAX)
            upgrade.copy(gold = upgrade.gold + reservedGold)
        }
    }

    private fun buyMinimumWeapon(game: Game, taps: Int, targetBossSeconds: Double, reservedGold: Double): Game {
        val encounter = game.copy(defeated = 10, bossMs = 0).beginBoss()
        // This only informs a test player's purchases; enemy HP is fixed by progress/config.
        // Include legally earned crit and militia in the forecast, but roll actual crits in run().
        val dpsPerPower = expectedDps(game, taps) / game.power
        val normalTarget = game.normalHpMax / (5 * dpsPerPower / taps)
        val seconds = if (game.farming) encounter.bossMs / 1000.0 * .7 else targetBossSeconds
        val bossTarget = encounter.hpMax / (seconds * dpsPerPower)
        val required = max(normalTarget, bossTarget)
        if (game.power >= required) return game
        return buyBestWeaponGain(game, reservedGold)
    }

    /** Chooses one legal action and never spends the city reservation. */
    private fun buyBestWeaponGain(game: Game, reservedGold: Double): Game {
        var best = game
        var bestGain = 0.0
        val upgraded = game.upgrade(1)
        if (upgraded.gold < game.gold && upgraded.gold >= reservedGold) {
            best = upgraded
            bestGain = (upgraded.power - game.power) / (game.gold - upgraded.gold)
        }
        for (index in 0 until game.stage) {
            if (index == game.equipped) continue
            val equipped = game.equip(index)
            val gain = equipped.power - game.power
            val cost = game.gold - equipped.gold
            if (gain <= 0 || equipped.gold < reservedGold) continue
            if (cost == 0.0) return equipped
            if (gain / cost > bestGain) {
                best = equipped; bestGain = gain / cost
            }
        }
        return best
    }

    /** Makes newly opened weapons observable rather than letting a greedy choice skip them. */
    private fun buySequentialWeapon(game: Game, reservedGold: Double): Game {
        val nextUnowned = (0 until game.stage).firstOrNull { game.arms[it] == 0 }
        if (nextUnowned != null) {
            val bought = game.equip(nextUnowned)
            return if (bought.gold >= reservedGold) bought else game
        }
        val equipped = game.equip((game.stage - 1).coerceAtMost(game.arms.lastIndex))
        val upgraded = equipped.upgrade(1)
        return if (upgraded.gold >= reservedGold) upgraded else equipped
    }

    private fun buyCity(game: Game, budget: Double, paybackSeconds: Double): Game {
        var best = game
        var bestReturn = 1.0 / paybackSeconds
        for (index in businesses.indices) {
            if (game.stage < businesses[index].unlock) continue
            val price = game.shopCost(index)
            if (price <= budget) {
                val bought = game.invest(index)
                val marginalReturn = (bought.income - game.income) / price
                if (marginalReturn >= bestReturn) { best = bought; bestReturn = marginalReturn }
            }
            if (game.canModernize(index) && game.modernizationCost(index) <= budget) {
                val modern = game.modernize(index)
                val marginalReturn = (modern.income - game.income) / game.modernizationCost(index)
                if (marginalReturn >= bestReturn) { best = modern; bestReturn = marginalReturn }
            }
        }
        return best
    }
}
