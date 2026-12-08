package ru.skvozveka

import java.io.File
import java.util.Locale
import org.junit.Test

class CampaignBalanceTest {
    @Test
    fun comparePreparationAndCityEconomy() {
        val fixedBosses = defaultBalance.copy(
            ordinaryBossMultiplier = 24.0, chiefBossMultiplier = 48.0,
            rulerBossMultiplier = 65.0, bossRewardMultiplier = 16.0,
            chiefRewardMultiplier = 30.0, rulerRewardMultiplier = 50.0,
        )
        val profiles = linkedMapOf(
            "baseline" to defaultBalance,
            "bosses" to fixedBosses,
            "city-100" to fixedBosses.copy(businessPaybackSeconds = 100.0,
                modernizationIncomeMultiplier = 6_000.0, modernizationCostMultiplier = 90.0),
            "city-70" to fixedBosses.copy(businessPaybackSeconds = 70.0,
                modernizationIncomeMultiplier = 9_000.0, modernizationCostMultiplier = 65.0),
            "city-45" to fixedBosses.copy(businessPaybackSeconds = 45.0,
                modernizationIncomeMultiplier = 12_000.0, modernizationCostMultiplier = 45.0),
        )
        val moderateBosses = fixedBosses.copy(chiefBossMultiplier = 36.0, rulerBossMultiplier = 60.0,
            weaponMilestoneMultiplier = 1.65)
        profiles["moderate"] = moderateBosses
        profiles["moderate-city-140"] = moderateBosses.copy(businessPaybackSeconds = 140.0,
            modernizationIncomeMultiplier = 1_000.0, modernizationCostMultiplier = 200.0)
        profiles["moderate-city-170"] = moderateBosses.copy(businessPaybackSeconds = 170.0,
            modernizationIncomeMultiplier = 1_180.0, modernizationCostMultiplier = 200.0)
        profiles["moderate-city-late"] = moderateBosses.copy(businessPaybackSeconds = 190.0,
            modernizationIncomeMultiplier = 1_350.0, modernizationCostMultiplier = 240.0)
        val directory = File("build/reports/campaign-balance").apply { mkdirs() }
        val report = buildString {
            appendLine("# Баланс кампании")
            appendLine()
            appendLine("Сравнение через production Game. Seed 17, таланты заработаны в бою, цель предбоевой подготовки 16 с. " +
                "Длительность указана в модельных минутах. Успешные попытки, фарм и пассив учитываются отдельно.")
            appendLine()
            appendLine("| Конфиг | Тапов/с | Покупки | Боссов | Минут | Первый повтор | Боссы 12–20 с | Волны 3–8 тапов/врага | Середины эпох 30–60% | Пассив этап 100 |")
            appendLine("|---|---:|---|---:|---:|---:|---:|---:|---:|---:|")
            for ((profile, balance) in profiles) {
                for ((taps, budget) in listOf(6 to 0.0, 6 to .35, 3 to .35)) {
                    val strategy = if (budget > 0) "mixed" else "weapon"
                    val scenario = EconomyScenario("$profile-$taps-$strategy", tapsPerSecond = taps, balance = balance,
                        cityBudget = budget, learnTalents = true, targetBossSeconds = 16.0, maxSteps = 300_000)
                    val run = EconomyScenarioRunner.run(scenario)
                    val mids = (5..95 step 10).count { stage ->
                        passiveShare(run.waves.filter { it.stage == stage }) in .30.. .60
                    }
                    val bossInRange = run.waves.count { it.winningBossMilliseconds in 12_000..20_000 }
                    val normalInRange = run.waves.count { it.normalKills > 0 && it.normalHits.toDouble() / it.normalKills in 3.0..8.0 }
                    val firstRetry = run.waves.firstOrNull { it.retries > 0 }?.stage?.toString() ?: "—"
                    val finalPassive = run.waves.filter { it.stage == LAST_STAGE }.takeIf { it.size == 10 }
                        ?.let { format(100 * passiveShare(it)) + "%" } ?: "—"
                    appendLine("| $profile | $taps | $strategy | ${run.waves.size} | ${format(run.milliseconds / 60_000.0)} | " +
                        "$firstRetry | $bossInRange | $normalInRange | $mids/10 | $finalPassive |")
                    EconomyReporting.writeCampaign(directory, scenario, run)
                }
            }
            appendLine()
            appendLine("Доля пассива рассчитана по сумме боевых и пассивных начислений на этапе. " +
                "Диапазон обычных врагов проверен по среднему для волны; фарм и ополчение влияют на это среднее.")
            profiles.forEach { (name, config) -> appendLine("- `$name` — `$config`") }
        }
        File(directory, "README.md").writeText(report)
        println(report)
    }

    @Test
    fun measureOpeningWithAllGoldSpentOnCurrentWeapon() {
        val previous = BalanceConfig()
        val candidate = previous.copy(ordinaryBossMultiplier = 24.0, chiefBossMultiplier = 36.0,
            rulerBossMultiplier = 60.0, bossRewardMultiplier = 16.0, chiefRewardMultiplier = 30.0,
            rulerRewardMultiplier = 50.0, weaponMilestoneMultiplier = 1.65)
        val root = File("build/reports/early-weapon-rush").apply { mkdirs() }
        val report = buildString {
            appendLine("# Первые четыре этапа при вложении всей казны в оружие")
            appendLine()
            appendLine("6 тапов/с, seed 17, очки талантов заработаны в бою. Секунды включают десять волн каждого этапа.")
            appendLine("«Макс» тратит доступную казну на исходную палку на входе в этап и затем раз в секунду. " +
                "В сценарии с накоплением первые два этапа проходят с палкой 1-го уровня, затем применяется та же покупка. Промыслы отключены.")
            appendLine()
            appendLine("| Баланс | Покупки | Этап | Секунд | Тапов по обычным | Сумма времени успешных боссов, с | Уровень оружия к концу |")
            appendLine("|---|---|---:|---:|---:|---:|---:|")
            val profiles = listOf("previous" to previous, "before-10x" to defaultBalance.copy(stoneDifficultyPeak = 1.0, firstStageDifficultyPeak = 1.0),
                "before-50x" to defaultBalance.copy(stoneDifficultyPeak = 10.0, firstStageDifficultyPeak = 1.0),
                "stage1-candidate" to defaultBalance.copy(firstStageDifficultyPeak = 5.0),
                "shipped" to defaultBalance, "moderate" to candidate)
            for ((label, config) in profiles) {
                for ((name, policy, start) in listOf(
                    Triple("control", EconomyPurchasePolicy.CONTROL, 1),
                    Triple("max", EconomyPurchasePolicy.BULK_CURRENT_WEAPON, 1),
                    Triple("switch", EconomyPurchasePolicy.AGGRESSIVE, 1),
                    Triple("save-then-max", EconomyPurchasePolicy.BULK_CURRENT_WEAPON, 3),
                )) {
                    val scenario = EconomyScenario("$label-$name", balance = config, cityBudget = 0.0, learnTalents = true,
                        targetBossSeconds = 16.0, lastStage = 4, maxSteps = 60_000, purchasePolicy = policy,
                        weaponPurchasesFromStage = start)
                    val run = EconomyScenarioRunner.run(scenario)
                    if (label == "shipped" && name in listOf("max", "switch")) {
                        org.junit.Assert.assertEquals("Opening must remain passable", 40, run.waves.size)
                        val third = run.waves.filter { it.stage == 3 }
                        val tapsPerEnemy = third.sumOf { it.normalHits }.toDouble() / third.sumOf { it.normalKills }
                        org.junit.Assert.assertTrue("Stage 3 must resist all-in upgrades: $tapsPerEnemy",
                            tapsPerEnemy >= 20.0)
                    }
                    EconomyReporting.writeCampaign(root, scenario, run)
                    for (stage in 1..4) {
                        val waves = run.waves.filter { it.stage == stage }
                        if (waves.size != 10) continue
                        val end = waves.last().ending
                        appendLine("| $label | $name | $stage | ${format(waves.sumOf { it.milliseconds } / 1000.0)} | " +
                            "${waves.sumOf { it.normalHits }} | ${format(waves.sumOf { it.winningBossMilliseconds } / 1000.0)} | " +
                            "${end.arms[end.equipped]} |")
                    }
                    if (run.waves.size != 40) appendLine("| $label | $name | Стоп: ${run.ending.stage}/${run.ending.wave} | — | — | — | — |")
                }
            }
        }
        File(root, "README.md").writeText(report)
        println(report)
    }

    private fun passiveShare(waves: List<EconomyWave>): Double {
        val passive = waves.sumOf { it.passiveGold }
        val total = passive + waves.sumOf { it.combatGold }
        return if (total > 0) passive / total else 0.0
    }

    private fun format(value: Double) = String.format(Locale.US, "%.2f", value)
}
