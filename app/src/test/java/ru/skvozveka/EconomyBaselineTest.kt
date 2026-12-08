package ru.skvozveka

import java.io.File
import java.util.Locale
import kotlin.math.ceil
import org.junit.Test

/** Measurement, not a balance acceptance test. All purchases go through the production model. */
class EconomyBaselineTest {
    private enum class Strategy { WEAPON, MIXED, CITY }
    private data class Row(
        val stage: Int, val wave: Int, val seconds: Double, val bossSeconds: Double,
        val normalHits: Int, val bossHits: Int, val retries: Int, val start: Game,
        val combat: Double, val passive: Double, val spent: Double, val end: Game,
    )

    @Test
    fun exportReachableCampaignsWithoutChangingBalance() {
        val out = File("build/reports/economy-baseline").apply { mkdirs() }
        val summary = StringBuilder("# Текущая экономика: измерение Kotlin-модели\n\n")
        summary.append("Это baseline, не новый баланс и не доказательство длительности живой игры. " +
            "Все деньги заработаны в модели; покупки выполняются через Game. " +
            "Нет стартовых подарков, офлайна, критов или талантов. " +
            "Бот покупает новое оружие и улучшает его до уровня 25; это политика бота, не лимит игры. " +
            "Город выбирает лучшую доступную предельную окупаемость не хуже 400 с; " +
            "модернизации проверяются раз в модельную секунду. " +
            "CITY покупает город до оружия, MIXED — после, WEAPON не инвестирует. " +
            "После провала повтор через череп моделируется немедленно. " +
            "Меню, чтение, отдых, ожидание и офлайн занимают ноль секунд.\n\n")
        summary.append("3 тапа/с = шаг 334 мс; 6 тапов/с = 167 мс (как в прежнем регрессионном боте). " +
            "Время босса включает шаг последнего удара. Доля пассива считается по фактически " +
            "начисленным деньгам за волну/этап, а не по сравнению мгновенного дохода и суток.\n\n")
        summary.append("| Стратегия | Тапов/с (номинально) | Минут | Боссов | Повторы | Боссы < 5 с | Боссы 12–20 с | Доля пассива |\n")
        summary.append("|---|---:|---:|---:|---:|---:|---:|---:|\n")
        val campaigns = linkedMapOf<String, List<Row>>()
        for (strategy in Strategy.entries) for (taps in listOf(3, 6)) {
            val (rows, elapsed) = simulate(strategy, taps)
            val id = "${strategy.name.lowercase()}-$taps"
            campaigns[id] = rows
            File(out, "$id-waves.csv").writeText(waveCsv(rows, taps))
            File(out, "$id-stages.csv").writeText(stageCsv(rows))
            val combat = rows.sumOf { it.combat }
            val passive = rows.sumOf { it.passive }
            summary.append("| $strategy | $taps | ${f(elapsed / 60)} | ${rows.size} | " +
                "${rows.sumOf { it.retries }} | ${rows.count { it.bossSeconds < 5 }} | " +
                "${rows.count { it.bossSeconds in 12.0..20.0 }} | ${f(100 * passive / (combat + passive))}% |\n")
            check(rows.size == 1000) { "$id reached only ${rows.size} bosses" }
            check(rows.all { it.end.gold.isFinite() && it.end.gold >= 0 })
        }
        val mixed = checkNotNull(campaigns["mixed-6"])
        summary.append("\n## Контрольные этапы: MIXED, 6 тапов/с, волна 10\n\n")
        summary.append("| Этап | Герой | Оружие / уровень | Урон тапа при входе | HP босса | Ударов фактически | Время босса, с | Награда |\n")
        summary.append("|---|---:|---|---:|---:|---:|---:|---:|\n")
        for (r in mixed.filter { it.wave == 10 && it.stage in listOf(1, 3, 4, 10, 11, 20, 50, 90, 100) }) {
            val g = r.start
            summary.append("| ${r.stage} | ${g.level} | ${g.equipped + 1} / ${g.arms[g.equipped]} | " +
                "${f(g.power)} | ${f(g.hpMax)} | ${r.bossHits} | ${f(r.bossSeconds)} | ${f(reward(g.waveIndex) * 10)} |\n")
        }
        summary.append("\n## Доля пассива в середине каждой эпохи (этапы 5/15/…/95)\n\n")
        summary.append("| Этап | MIXED 3 тапа/с | MIXED 6 тапов/с |\n|---|---:|---:|\n")
        for (stage in 5..95 step 10) {
            val shares = listOf(3, 6).map { taps ->
                val group = checkNotNull(campaigns["mixed-$taps"]).filter { it.stage == stage }
                val p = group.sumOf { it.passive }
                f(100 * p / (p + group.sumOf { it.combat })) + "%"
            }
            summary.append("| $stage | ${shares[0]} | ${shares[1]} |\n")
        }
        val near5000 = mixed.minBy { kotlin.math.abs(it.start.power - 5000) }
        summary.append("\n## Достижимый пример около 5000 урона\n\n" +
            "MIXED/6, этап ${near5000.stage}, волна ${near5000.wave}: " +
            "тап ${f(near5000.start.power)}, HP босса ${f(near5000.start.hpMax)}, " +
            "фактически ${near5000.bossHits} ударов за ${f(near5000.bossSeconds)} с. " +
            "Это состояние заработано ботом, не реконструкция сохранения пользователя.\n")
        summary.append("\n## Выводы baseline\n\n" +
            "- Длительность босса зависит от стратегии покупок; число боёв в целевом диапазоне показано в таблице.\n" +
            "- При выбранной политике покупки города смешанная стратегия не обгоняет оружейную; " +
            "это измерение данной политики, не математическое доказательство для всех стратегий.\n" +
            "- Сравнивать целевые 30–60% пассива следует по таблице середин эпох выше. " +
            "Общая доля за кампанию взвешена абсолютной казной и сильно смещена к поздним этапам.\n" +
            "- При одинаковом числе ударов по обычному врагу обычный босс с множителем HP ×8 " +
            "занимает примерно в восемь раз больше ударов; это не гарантирует 12–20 с " +
            "при 6 тапах/с. Нужна совместная настройка оружия, вех, HP и доходов, " +
            "а не только увеличение HP одного босса.\n")
        summary.append("\n## Как читать CSV\n\n" +
            "Каждый *-waves.csv содержит 1000 волн; *-stages.csv — 100 этапов. " +
            "Сборка фиксируется при первом появлении босса. boss_seconds — сумма времени всех попыток, " +
            "без промежуточного фарма; wave_seconds включает фарм и все попытки. " +
            "normal_hits включает фарм после проигрыша. combat_gold/passive_gold — валовые поступления, " +
            "spent_gold — реально оплаченные покупки, gold_end — остаток. " +
            "best_city_roi_seconds — лучшая доступная по прогрессу предельная окупаемость " +
            "(покупка или модернизация), независимо от наличия денег; пусто, если нет кандидата. " +
            "required_tap_12s/20s — теоретический урон одного тапа для этого HP при номинальной " +
            "частоте без критов и ополчения. ceil_hits_at_spawn не учитывает улучшения внутри боя.\n\n" +
            "## Границы\n\n" +
            "Не рассчитаны индивидуальные лимиты оружия и предложенные коэффициенты. " +
            "Не покрыты сценарии критов/ополчения, офлайна, долгого фарма и богатого старого сохранения. " +
            "Это отдельные следующие измерения, а не скрытые допущения baseline. " +
            "Общий предел 100 пока технический; бот с целью 25 не доказывает достаточность всех лимитов.\n")
        File(out, "README.md").writeText(summary.toString())
        println(summary)
    }

    private fun simulate(strategy: Strategy, taps: Int): Pair<List<Row>, Double> {
        var game = Game()
        val rows = mutableListOf<Row>()
        val step = if (taps == 6) 167L else 334L
        var ticks = 0
        var waveTicks = 0
        var bossTicks = 0
        var normalHits = 0
        var bossHits = 0
        var retries = 0
        var combat = 0.0
        var passive = 0.0
        var spent = 0.0
        var bossStart: Game? = null
        while (game.endless == 0 && ticks < 1_000_000) {
            val beforePurchase = game.gold
            val cityTurn = ticks % taps == 0
            if (strategy == Strategy.CITY && cityTurn) game = invest(game)
            if (game.equipped < game.stage - 1) game = game.equip(game.stage - 1)
            if (game.arms[game.equipped] < 25) game = game.upgrade(1)
            if (strategy == Strategy.MIXED && cityTurn) game = invest(game)
            spent += beforePurchase - game.gold
            if (game.farming && !game.boss) {
                game = game.beginBoss()
                retries++
            }
            if (game.boss && bossStart == null) bossStart = game
            val wasBoss = game.boss
            if (wasBoss) { bossHits++; bossTicks++ } else normalHits++
            val before = game
            val hit = game.hit(false).first
            combat += hit.gold - before.gold
            if (!before.boss && hit.boss && bossStart == null) bossStart = hit
            game = hit.tick(step, true)
            passive += game.gold - hit.gold
            waveTicks++
            ticks++
            check(game.gold.isFinite() && game.gold >= 0 && game.hp.isFinite())
            if (game.bosses > before.bosses) {
                rows += Row(before.stage, before.wave, waveTicks * step / 1000.0,
                    bossTicks * step / 1000.0, normalHits, bossHits, retries,
                    checkNotNull(bossStart), combat, passive, spent, game)
                waveTicks = 0; bossTicks = 0; normalHits = 0; bossHits = 0; retries = 0
                combat = 0.0; passive = 0.0; spent = 0.0; bossStart = null
            }
        }
        return rows to ticks * step / 1000.0
    }

    private fun invest(initial: Game): Game {
        var game = initial
        businesses.indices.filter { game.canModernize(it) }
            .sortedBy { game.modernizationCost(it) }.forEach { game = game.modernize(it) }
        val best = businesses.indices
            .filter { game.stage >= businesses[it].unlock && game.gold >= game.shopCost(it) }
            .maxByOrNull { (game.invest(it).income - game.income) / game.shopCost(it) }
        if (best != null) {
            val bought = game.invest(best)
            if ((bought.income - game.income) / game.shopCost(best) >= 1.0 / 400) game = bought
        }
        return game
    }

    private fun bestRoi(game: Game): Double? {
        // Counterfactual affordability is used only to quote the marginal gain, never by the bot.
        val rich = game.copy(gold = 1e100)
        val candidates = mutableListOf<Double>()
        for (i in businesses.indices) {
            if (game.stage < businesses[i].unlock) continue
            val delta = rich.invest(i).income - rich.income
            if (delta > 0) candidates += game.shopCost(i) / delta
            if (game.canModernize(i)) {
                val modernDelta = rich.modernize(i).income - rich.income
                if (modernDelta > 0) candidates += game.modernizationCost(i) / modernDelta
            }
        }
        return candidates.minOrNull()
    }

    private fun waveCsv(rows: List<Row>, taps: Int): String = buildString {
        appendLine("stage,wave,wave_seconds,boss_seconds,normal_hits,boss_hits,retries,hero_level,weapon_index,weapon_level,weapon_cap,perks,shops,modern_levels,tap_damage,expected_dps,enemy_hp,boss_hp,boss_limit_seconds,ceil_hits_at_spawn,required_tap_12s,required_tap_20s,boss_reward,combat_gold,passive_gold,passive_share,spent_gold,gold_end,income_per_second,best_city_roi_seconds,next_upgrade_cost")
        for (r in rows) {
            val g = r.start
            val hp = g.hpMax
            appendLine(listOf(r.stage, r.wave, f(r.seconds), f(r.bossSeconds), r.normalHits,
                r.bossHits, r.retries, g.level, g.equipped, g.arms[g.equipped],
                g.weaponLevelCap(g.equipped), g.perks.joinToString(";"),
                g.shops.joinToString(";"), g.modernLevels.joinToString(";"),
                f(g.power), f(taps * g.power), f(enemyHp(g.waveIndex)), f(hp), g.bossMs / 1000,
                ceil(hp / g.power).toLong(), f(hp / (taps * 12)), f(hp / (taps * 20)),
                f(reward(g.waveIndex) * 10), f(r.combat), f(r.passive),
                f(r.passive / (r.combat + r.passive)), f(r.spent), f(r.end.gold),
                f(g.income), bestRoi(g)?.let(::f) ?: "", f(upgradeCost(g.equipped, g.arms[g.equipped])))
                .joinToString(","))
        }
    }

    private fun stageCsv(rows: List<Row>): String = buildString {
        appendLine("stage,seconds,boss_seconds,retries,combat_gold,passive_gold,passive_share,spent_gold")
        for ((stage, group) in rows.groupBy { it.stage }) {
            val combat = group.sumOf { it.combat }
            val passive = group.sumOf { it.passive }
            appendLine(listOf(stage, f(group.sumOf { it.seconds }), f(group.sumOf { it.bossSeconds }),
                group.sumOf { it.retries }, f(combat), f(passive), f(passive / (combat + passive)),
                f(group.sumOf { it.spent })).joinToString(","))
        }
    }

    private fun f(value: Double) = String.format(Locale.US, "%.9g", value)
}
