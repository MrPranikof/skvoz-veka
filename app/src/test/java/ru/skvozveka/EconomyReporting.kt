package ru.skvozveka

import java.io.File
import java.util.Locale

/** Reports observe production Game; they do not implement a parallel economy. */
internal object EconomyReporting {
    private fun f(value: Double) = String.format(Locale.US, "%.8g", value)
    private fun nullableSeconds(milliseconds: Long?) = milliseconds?.let { f(it / 1000.0) } ?: "not_repaid"

    fun writeCampaign(root: File, scenario: EconomyScenario, run: EconomyRun) {
        root.mkdirs()
        File(root, "${scenario.name}.csv").writeText(buildString {
            appendLine("stage,wave,seconds,boss_seconds_all_attempts,boss_seconds_winning_attempt,farm_seconds,normal_hits,normal_kills,taps_per_normal,boss_type,boss_hp,boss_timer_at_entry_ms,tap,weapon_index,weapon_level,weapon_cap,hero_level,perks,combat,passive,offline,weapon_spent,city_spent,city_reserved,city_payback_seconds,retries,gold_end,power_end,next_weapon_affordability,best_city_marginal_return")
            for (row in run.waves) {
                val game = row.ending
                val next = game.equipped + 1
                val affordability = if (next < game.stage && next < weaponContent.size)
                    game.gold / weaponCost(next, game.balance) else 0.0
                val roi = businesses.indices.filter { game.stage >= businesses[it].unlock }
                    .maxOfOrNull { index ->
                        val price = game.shopCost(index)
                        // A quote, not an earned campaign state. Its money never returns to the run.
                        val bought = game.copy(gold = price).invest(index)
                        (bought.income - game.income) / price
                    } ?: 0.0
                appendLine(listOf(row.stage, row.wave, f(row.milliseconds / 1000.0),
                    f(row.bossMilliseconds / 1000.0), f(row.winningBossMilliseconds / 1000.0),
                    f(row.farmingMilliseconds / 1000.0), row.normalHits, row.normalKills,
                    f(row.normalHits.toDouble() / row.normalKills.coerceAtLeast(1)),
                    if (row.build.lord) "ruler" else if (row.build.chief) "chief" else "boss",
                    f(row.build.hpMax), row.build.bossMs, f(row.build.power), row.build.equipped,
                    row.build.arms[row.build.equipped], row.build.weaponLevelCap(row.build.equipped),
                    row.build.level, row.build.perks.joinToString(";"), f(row.combatGold),
                    f(row.passiveGold), f(row.offlineGold), f(row.weaponSpent), f(row.citySpent),
                    f(row.cityReserved), nullableSeconds(row.cityPaybackMilliseconds), row.retries,
                    f(game.gold), f(game.power), f(affordability), f(roi)).joinToString(","))
            }
        })
        File(root, "${scenario.name}-weapons.csv").writeText(buildString {
            appendLine("weapon_index,stage,wave,seconds,gold_before,purchase_cost,level,cap")
            run.weaponTransitions.forEach { transition ->
                appendLine(listOf(transition.weaponIndex + 1, transition.stage, transition.wave,
                    f(transition.milliseconds / 1000.0), f(transition.goldBefore), f(transition.purchaseCost),
                    transition.level, transition.cap).joinToString(","))
            }
        })
        File(root, "${scenario.name}-checkpoints.md").writeText(buildString {
            appendLine("# ${scenario.name}: контрольные этапы")
            appendLine()
            appendLine("Политика: `${scenario.purchasePolicy}`; горизонт возврата города: ${f(scenario.cityPaybackSeconds)} с. " +
                "Нецелевые политики резервируют `${f(100 * scenario.cityBudget)}%` казны до оружейной покупки. " +
                "Первая покупка каждого оружия записана в `-weapons.csv`; строка 100 появляется только при реально заработанном переходе.")
            appendLine("Итоговая казна: ${f(run.ending.gold)}; мощность: ${f(run.ending.power)}; " +
                "Первое покрытие накопленных городских расходов доходом на тот момент: ${nullableSeconds(run.cityPaybackMilliseconds)} с от старта сценария.")
            appendLine()
            appendLine("| Этап | Боссов | Тапов/обычного врага¹ | Боссы: мин–макс, с² | Фарм, с | Повторы | Пассив за этап | Оружие³ / ур. / предел |")
            appendLine("|---|---:|---:|---:|---:|---:|---:|---|")
            for (stage in listOf(1, 3, 4, 10, 11, 20, 50, 90, 100)) {
                val rows = run.waves.filter { it.stage == stage }
                if (rows.isEmpty()) continue
                val passive = rows.sumOf { it.passiveGold }
                val total = passive + rows.sumOf { it.combatGold }
                val last = rows.last().ending
                appendLine("| $stage | ${rows.size} | ${f(rows.sumOf { it.normalHits }.toDouble() / rows.sumOf { it.normalKills }.coerceAtLeast(1))} | " +
                    "${f(rows.minOf { it.winningBossMilliseconds } / 1000.0)}–${f(rows.maxOf { it.winningBossMilliseconds } / 1000.0)} | " +
                    "${f(rows.sumOf { it.farmingMilliseconds } / 1000.0)} | ${rows.sumOf { it.retries }} | ${f(100 * passive / total)}% | " +
                    "${last.equipped + 1} / ${last.arms[last.equipped]} / ${last.weaponLevelCap(last.equipped)} |")
            }
            appendLine()
            appendLine("¹ Включает фарм и ополчение; это агрегат, не число ударов по каждому отдельному врагу. " +
                "² Успешная попытка, квантуется интервалом тапа; все попытки и фарм отдельно в CSV. " +
                "³ Номер с единицы. Доступность в CSV относится к оружию после текущего в руках, а не обязательно к новому этапу.")
            appendLine("Первое покрытие расходов — накопленный пассивный доход после первой городской покупки против городских трат на тот момент; " +
                "последующие вложения не переоцениваются, это не окупаемость всей цепочки. Журнал -weapons.csv отражает только первую покупку, " +
                "не доказывает достаточность предела/доступность следующего предмета. Сборка — на входе в успешную попытку; " +
                "улучшения во время боя разрешены. Часы модели не включают отдых и меню.")
        })
    }
}
