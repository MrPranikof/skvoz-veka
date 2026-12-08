package ru.skvozveka

import java.io.File
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class EconomyScenarioTest {
    @Test
    fun scenarioClockDoesNotRoundSixTapsPerSecondDownTo996Milliseconds() {
        for (taps in listOf(3, 6, 7, 12)) {
            assertEquals(1000L, EconomyScenarioRunner.elapsedMillis(taps, taps))
            assertEquals(60000L, EconomyScenarioRunner.elapsedMillis(60 * taps, taps))
        }
        val run = EconomyScenarioRunner.run(EconomyScenario("clock", lastStage = 1))
        assertEquals(EconomyScenarioRunner.elapsedMillis(run.steps, 6), run.milliseconds)
        assertEquals(run.milliseconds, run.waves.sumOf { it.milliseconds })
        assertEquals(run.normalHits, run.waves.sumOf { it.normalHits })
        assertEquals(100, run.waves.sumOf { it.normalKills })
        assertTrue(run.waves.all { it.winningBossMilliseconds <= it.bossMilliseconds })
    }

    @Test
    fun seededScenarioIsReproducibleAndDoesNotSpendUnearnedPoints() {
        val scenario = EconomyScenario("seeded", learnTalents = true, lastStage = 5)
        val first = EconomyScenarioRunner.run(scenario)
        val second = EconomyScenarioRunner.run(scenario)
        assertEquals(first, second)
        assertEquals(6, first.ending.stage)
        assertTrue(first.ending.perks.sum() > 0)
        assertTrue(first.ending.points >= 0)
        assertTrue(first.waves.all { it.ending.gold >= 0 && it.ending.points >= 0 })
    }

    @Test
    fun offlineIncomeIsCountedOnceAndOnlyFromOwnedBusinesses() {
        val initial = EconomyScenarioRunner.run(EconomyScenario("earn-town", lastStage = 5)).ending
        assertTrue(initial.income > 0)
        val base = EconomyScenario("resume", lastStage = initial.stage, offlineAtStage = initial.stage,
            offlineSeconds = 14400.0)
        val run = EconomyScenarioRunner.run(base, initial)
        assertEquals(initial.offline(14400.0), run.waves.sumOf { it.offlineGold }, 0.0)
        val capped = EconomyScenarioRunner.run(base.copy(offlineSeconds = 1e9), initial)
        assertEquals(initial.offline(1e9), capped.waves.sumOf { it.offlineGold }, 0.0)
        val noTown = EconomyScenarioRunner.run(base.copy(lastStage = 1, offlineAtStage = 1))
        assertEquals(0.0, noTown.waves.sumOf { it.offlineGold }, 0.0)
    }

    @Test
    fun strongerFixedBossRequiresRealPreparationRatherThanInfiniteImmediateRetries() {
        // Keep this deliberately extreme boss fixture fixed when shipped weapon curves change.
        val config = BalanceConfig(ordinaryBossMultiplier = 100.0, chiefBossMultiplier = 150.0)
        val run = EconomyScenarioRunner.run(EconomyScenario("preparation", balance = config,
            cityBudget = 0.0, lastStage = 4, maxSteps = 100000))
        assertEquals(5, run.ending.stage)
        assertTrue(run.retries > 0)
        assertTrue(run.normalHits > 400) // Includes real farm after failed attempts.
        assertTrue(run.waves.any { it.retries > 0 && it.weaponSpent > 0 })
    }

    @Test
    fun richAboveCapFixtureIsKeptSeparateAndDoesNotLosePaidLevels() {
        // Deliberately synthetic migration/stress fixture, not a claimed earned fresh campaign.
        val legacy = Game(stage = 90, gold = 1e45,
            arms = List(100) { if (it == 0) 123 else if (it < 90) 25 else 0 }, equipped = 89)
        val run = EconomyScenarioRunner.run(EconomyScenario("legacy-fixture", lastStage = 90), legacy)
        assertEquals(123, run.ending.arms[0])
        assertEquals(91, run.ending.stage)
        assertTrue(run.ending.gold.isFinite() && run.ending.gold >= 0)
    }

    @Test
    fun policyVariantsUseOnlyEarnedProgressAndSequentialReportsWeaponTransitions() {
        val control = EconomyScenarioRunner.run(EconomyScenario("control", lastStage = 4,
            cityBudget = 0.0, purchasePolicy = EconomyPurchasePolicy.CONTROL))
        val aggressive = EconomyScenarioRunner.run(EconomyScenario("aggressive", lastStage = 4,
            cityBudget = .35, purchasePolicy = EconomyPurchasePolicy.AGGRESSIVE))
        val sequential = EconomyScenarioRunner.run(EconomyScenario("sequential", lastStage = 4,
            cityBudget = 0.0, purchasePolicy = EconomyPurchasePolicy.SEQUENTIAL_EVERY_WEAPON))
        for (run in listOf(control, aggressive, sequential)) {
            assertTrue(run.ending.gold.isFinite() && run.ending.gold >= 0)
            assertTrue(run.ending.points >= 0)
            assertTrue(run.weaponTransitions.all { transition ->
                transition.weaponIndex in 1 until LAST_STAGE && transition.level == 1 &&
                    transition.cap == run.ending.weaponLevelCap(transition.weaponIndex) &&
                    transition.purchaseCost >= 0 && transition.goldBefore >= transition.purchaseCost
            })
        }
        assertTrue(aggressive.waves.any { it.cityReserved > 0 })
        assertEquals(sequential.weaponTransitions.map { it.weaponIndex }.sorted(),
            sequential.weaponTransitions.map { it.weaponIndex })
        assertTrue("Sequential policy should legally buy opened weapons", sequential.weaponTransitions.isNotEmpty())
    }

    @Test
    fun exportAdaptivePurchasePoliciesWithoutAFixedWeaponLevelTarget() {
        val root = File("build/reports/economy-scenarios").apply { mkdirs() }
        val summary = StringBuilder("# Сценарии с выбором покупок по достижимой сборке\n\n")
        summary.append("Используется production Game и неизменённый baseline-конфиг. " +
            "Здесь нет универсальной цели «уровень 25»: бот сравнивает доступные покупки по приросту " +
            "силы/цене. Только CONTROL останавливается на пяти ожидаемых обычных тапах/целевом боссе; " +
            "AGGRESSIVE продолжает полезные покупки, SEQUENTIAL покупает каждое открытое оружие по порядку. " +
            "Обе новые политики резервируют 35% казны для города до оружейных расходов; CONTROL тратит долю остатка. " +
            "Решение покупки принимается раз в модельную секунду; это политика управления, не ограничение игры. " +
            "После неудачи сначала фармит/покупает, затем добровольно повторяет. " +
            "Время считается по границам 1000×номер_тапа/частота без накопления округления. При perks=true таланты оплачиваются только реально заработанными очками; крит имеет seed=17. " +
            "Офлайн и богатый legacy проверены отдельными тестами, не смешаны со свежими кампаниями.\n\n")
        summary.append("| Политика | Тапов/с | Таланты | Боссов | Минут | Повторы | Пассив за кампанию |\n|---|---:|---|---:|---:|---:|---:|\n")
        val policies = listOf(
            "control" to EconomyPurchasePolicy.CONTROL,
            "aggressive" to EconomyPurchasePolicy.AGGRESSIVE,
            "sequential" to EconomyPurchasePolicy.SEQUENTIAL_EVERY_WEAPON,
        )
        for (taps in listOf(3, 6)) for ((name, policy) in policies) {
            val scenario = EconomyScenario("$name-$taps", tapsPerSecond = taps, cityBudget = .35,
                purchasePolicy = policy, learnTalents = true)
            val run = EconomyScenarioRunner.run(scenario)
            assertTrue("${scenario.name}: stopped at ${run.ending.stage}/${run.ending.wave}", run.completed)
            assertEquals(1000, run.waves.size)
            val passive = run.waves.sumOf { it.passiveGold }
            val combat = run.waves.sumOf { it.combatGold }
            summary.append("| $name | $taps | да | ${run.waves.size} | ${f(run.milliseconds / 60000.0)} | ${run.retries} | ${f(100 * passive / (passive + combat))}% |\n")
            EconomyReporting.writeCampaign(root, scenario, run)
        }
        summary.append("\nЭто измерение дополнительных политик, не утверждённый новый баланс. " +
            "Индивидуальные пределы и целевые интервалы ещё не подобраны. " +
            "Время модели не включает отдых, меню и офлайн и не доказывает 12–15 часов живой игры.\n")
        File(root, "README.md").writeText(summary.toString())
        println(summary)
    }

    private fun f(value: Double) = String.format(Locale.US, "%.8g", value)
}
