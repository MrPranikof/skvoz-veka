package ru.skvozveka

import java.io.File
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

/** Deliberate experiments, never selected implicitly by GameStorage or the UI. */
class BalanceCandidateTest {
    @Test
    fun compareFixedBossAndCityCandidatesWithoutShippingThem() {
        val root = File("build/reports/balance-candidates").apply { mkdirs() }
        // Normal enemies target 3–8 taps: at six taps/s a 12–20s boss needs
        // roughly 9–40 normal-enemy HP. These fixed multipliers test the middle
        // of that interval; they never inspect a live player's power.
        val strongerBoss = defaultBalance.copy(ordinaryBossMultiplier = 24.0,
            chiefBossMultiplier = 36.0, rulerBossMultiplier = 60.0, bossRewardMultiplier = 20.0)
        val candidates = listOf(
            "baseline" to defaultBalance,
            "boss24-city200" to strongerBoss,
            "boss24-city300" to strongerBoss.copy(businessPaybackSeconds = 300.0),
            "boss24-city200-milestone1.5" to strongerBoss.copy(weaponMilestoneMultiplier = 1.5),
        )
        val report = buildString {
            appendLine("# Кандидаты: фиксированный HP и доход города")
            appendLine()
            appendLine("Эксперимент, не новый игровой баланс. Одна политика покупок, production Game, seed=17, " +
                "законно заработанные таланты. Покупка раз в модельную секунду, обычная цель — пять тапов, " +
                "предбоевая цель — 16 секунд с ожидаемыми критами и ополчением; повтор после подготовки по ожидаемому DPS. " +
                "Это ограничение бота: игрок может закупиться сильнее или слабее. Криты разыгрываются дискретно. " +
                "Технические пределы 100 не изменены и не доказаны этим экспериментом.")
            appendLine()
            appendLine("| Конфиг | Тапов/с | Город | Пройдено боссов | Минут | Повторы | Первая подготовка: этап | Медиана успешного босса, с | Боссы в 12–20с | Пассив | Середин эпох в 30–60% пассива¹ |")
            appendLine("|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|")
            for ((name, config) in candidates) for (taps in listOf(3, 6)) for (city in listOf(false, true)) {
                val scenario = EconomyScenario("$name-$taps-${if (city) "mixed" else "weapon"}",
                    tapsPerSecond = taps, balance = config, cityBudget = if (city) .35 else 0.0,
                    learnTalents = true, targetBossSeconds = 16.0)
                val run = EconomyScenarioRunner.run(scenario)
                EconomyReporting.writeCampaign(root, scenario, run)
                val wins = run.waves.map { it.winningBossMilliseconds / 1000.0 }.sorted()
                val median = if (wins.isEmpty()) 0.0 else (wins[(wins.size - 1) / 2] + wins[wins.size / 2]) / 2
                val passive = run.waves.sumOf { it.passiveGold }
                val income = passive + run.waves.sumOf { it.combatGold }
                val mids = (5..95 step 10).count { stage ->
                    val rows = run.waves.filter { it.stage == stage }
                    val town = rows.sumOf { it.passiveGold }
                    val total = town + rows.sumOf { it.combatGold }
                    rows.size == 10 && total > 0 && town / total in .3.. .6
                }
                appendLine("| $name | $taps | ${if (city) "mixed" else "weapon"} | ${run.waves.size}/1000 | " +
                    "${f(run.milliseconds / 60000.0)} | ${run.retries} | " +
                    "${run.waves.firstOrNull { it.retries > 0 }?.stage ?: "—"} | ${f(median)} | " +
                    "${wins.count { it in 12.0..20.0 }}/${wins.size} | ${f(100 * passive / income)}% | $mids/10 |")
                assertTrue(run.ending.gold.isFinite() && run.ending.gold >= 0)
                assertEquals(defaultBalance, Game().balance)
                // A rejected/stalled experiment belongs in the report, not a weakened acceptance assertion.
            }
            appendLine()
            appendLine("¹ Этапы 5/15/…/95, доля дохода за целый этап, не средняя доля за кампанию. " +
                "Интервал боссов 12–20с — цель для 6 тапов/с, для 3 тапов это наблюдение, не критерий. " +
                "Время всех неудачных боёв и фарма включено в минуты; успешная попытка отдельно в CSV. " +
                "Первая подготовка определяется первым завершённым боем с повтором; незавершённый участок отражается числом пройденных боссов. " +
                "Ни один кандидат автоматически не принимается: нужны разбор обычных врагов, наград, прохождения, " +
                "лимитов, сохранений и живой игры. Модельное время не доказывает 12–15 часов живой игры.")
            appendLine()
            for ((name, config) in candidates) appendLine("- `$name`: `$config`")
        }
        File(root, "README.md").writeText(report)
        println(report)
    }

    private fun f(value: Double) = String.format(Locale.US, "%.5g", value)
}
