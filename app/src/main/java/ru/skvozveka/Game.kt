package ru.skvozveka

import kotlin.math.*
import kotlin.random.Random

const val LAST_STAGE = 100
const val UPGRADE_MAX = Int.MAX_VALUE

data class UpgradeOffer(val levels: Int = 0, val cost: Double = 0.0)

/** The exact gold and XP granted by defeating the current encounter. */
data class VictoryQuote(val gold: Double = 0.0, val xp: Long = 0L)

data class Talent(val name: String, val effect: String, val limit: Int = Int.MAX_VALUE)
val talents = listOf(Talent("Меткость", "+1% к шансу крита", 25), Talent("Сокрушение", "+20% к силе крита", 25),
    Talent("Добытчик", "+5% к боевой награде"), Talent("Хозяйство", "+5% к доходу города"),
    Talent("Выдержка", "+1 с на босса", 15), Talent("Ополчение", "+1% урона тапа в секунду", 50),
    Talent("Долгий дозор", "+1 ч офлайн-дохода", 8))

data class Game(
    val stage: Int = 1, val wave: Int = 1, val defeated: Int = 0, val remainingHp: Double = -1.0,
    val bossMs: Long = 0, val farming: Boolean = false, val endless: Int = 0,
    val gold: Double = 0.0, val xp: Long = 0, val level: Int = 1, val equipped: Int = 0,
    val arms: List<Int> = List(weapons.size) { if (it == 0) 1 else 0 },
    val shops: List<Int> = List(businesses.size) { 0 }, val modern: List<Boolean> = List(businesses.size) { false },
    val perks: List<Int> = List(talents.size) { 0 }, val kills: Long = 0, val bosses: Long = 0,
    val highest: Double = 0.0,
    // Canonical save field. `modern` remains a v1 migration input (true means one upgrade).
    val modernLevels: List<Int> = List(businesses.size) { if (modern.getOrElse(it) { false }) 1 else 0 },
    val balance: BalanceConfig = defaultBalance,
    val encounterHealthScale: Double = 1.0,
) {
    val era get() = (stage - 1) / 10
    val boss get() = bossMs > 0
    val lord get() = stage % 10 == 0 && wave == 10 && endless == 0
    val chief get() = wave == 10
    val waveIndex get() = 10 * (stage - 1) + wave - 1 + endless
    /** Peak at stage 3, then blend back into the regular campaign before Copper Age. */
    private val stoneDifficulty get(): Double {
        val openingPeak = balance.firstStageDifficultyPeak
        val peak = balance.stoneDifficultyPeak
        return when (waveIndex) {
            in 3..9 -> openingPeak.pow((waveIndex - 2) / 7.0)
            in 10..19 -> openingPeak * (peak / openingPeak).pow((waveIndex - 9) / 10.0)
            in 20..29 -> peak
            in 30..99 -> peak.pow((100 - waveIndex) / 71.0)
            else -> 1.0
        }
    }
    private val bossDifficulty get() = sqrt(stoneDifficulty).coerceAtMost(2.0)
    val normalHpMax get() = enemyHp(waveIndex, balance) * stoneDifficulty * encounterHealthScale
    val hpMax get(): Double {
        if (!boss) return normalHpMax
        val multiplier = when {
            lord -> balance.rulerBossMultiplier
            chief -> balance.chiefBossMultiplier
            else -> balance.ordinaryBossMultiplier
        }
        val base = enemyHp(waveIndex, balance)
        // The capped boss bonus must stay above the regular enemy's uncapped curve.
        return base * max(bossDifficulty * multiplier, stoneDifficulty * 1.25) * encounterHealthScale
    }
    val hp get() = if (remainingHp < 0) hpMax else remainingHp
    val xpGoal get() = ceil(25 * level.toDouble().pow(1.5)).toLong()
    val points get() = level / 5 - perks.sum()
    val income get() = businesses.indices.sumOf { revenue(it) } * (1 + perks[3] * .05)
    val power get() = weaponPower(equipped, arms[equipped], balance) * (1 + balance.heroPowerPerLevel * level) *
        (1 + balance.collectionPowerPerWeapon * (arms.count { it > 0 } - 1))

    /** Candidate cap from this game's immutable balance config; legacy levels are never reduced. */
    fun weaponLevelCap(index: Int): Int = balance.weaponLevelCaps[index]

    /**
     * Quotes the rewards for defeating the active encounter without mutating progress.
     * Null chief/ruler multipliers deliberately fall back to the legacy boss multiplier.
     */
    fun victoryQuote(): VictoryQuote {
        val bossMultiplier = when {
            !boss -> 1.0
            lord -> balance.rulerRewardMultiplier ?: balance.bossRewardMultiplier
            chief -> balance.chiefRewardMultiplier ?: balance.bossRewardMultiplier
            else -> balance.bossRewardMultiplier
        }
        val xpReward = stage.toLong() * when {
            boss && lord -> 100L
            boss && chief -> 20L
            boss -> 5L
            else -> 1L
        }
        return VictoryQuote(
            gold = reward(waveIndex, balance) * bossMultiplier * (1 + .05 * perks[2]),
            xp = xpReward,
        )
    }

    fun modernLevel(index: Int): Int = modernLevels.getOrElse(index) {
        if (modern.getOrElse(index) { false }) 1 else 0
    }.coerceIn(0, businesses[index].forms.lastIndex)

    fun maxModernLevel(index: Int) = (era - businesses[index].unlockEra)
        .coerceIn(0, businesses[index].forms.lastIndex)
    fun businessName(index: Int) = businesses[index].nameAt(modernLevel(index))
    fun businessNameEn(index: Int) = businesses[index].nameEnAt(modernLevel(index))

    /** Catch-up upgrades are bought in order, at their original era's price. */
    fun modernizationCost(index: Int) = modernCost(businesses[index].unlockEra + modernLevel(index) + 1, balance)
    fun canModernize(index: Int) = index in businesses.indices && stage >= businesses[index].unlock &&
        shops[index] > 0 && modernLevel(index) < maxModernLevel(index)

    fun revenue(index: Int): Double {
        val count = shops[index]
        return businessBase(index, balance) / balance.businessPaybackSeconds * count * businessMilestones(count, balance) *
            balance.modernizationIncomeMultiplier.pow(modernLevel(index))
    }

    fun shopCost(index: Int) = ceil(businessBase(index, balance) * balance.businessGrowth.pow(shops[index]) *
        balance.modernizationIncomeMultiplier.pow(modernLevel(index)))
    fun offline(seconds: Double) = income * seconds.coerceIn(0.0, (4 + perks[6]) * 3600.0)
    fun beginBoss(): Game = if (!boss && defeated == 10) copy(
        farming = false, remainingHp = -1.0,
        bossMs = ((if (lord) balance.rulerBossSeconds else balance.ordinaryBossSeconds + (15 * (bossDifficulty - 1)).roundToLong())
            + perks[4]) * 1000L
    ) else this

    fun hit(critical: Boolean = Random.nextDouble() < perks[0] * .01): Pair<Game, Double> {
        val damage = power * (if (critical) 1 + perks[1] * .2 + 1 else 1.0)
        return strike(damage).copy(highest = max(highest, damage)) to damage
    }

    private fun strike(damage: Double): Game {
        if (damage < hp) return copy(remainingHp = hp - damage)
        val quote = victoryQuote()
        var next = copy(remainingHp = -1.0, kills = kills + 1,
            gold = gold + quote.gold, xp = xp + quote.xp)
        while (next.xp >= next.xpGoal) next = next.copy(xp = next.xp - next.xpGoal, level = next.level + 1)
        if (!boss) {
            if (farming) return next
            next = next.copy(defeated = defeated + 1)
            return if (next.defeated == 10) next.beginBoss() else next
        }
        next = next.copy(bossMs = 0, defeated = 0, bosses = bosses + 1)
        return when {
            stage == LAST_STAGE && (wave == 10 || endless > 0) -> next.copy(endless = endless + 1, wave = 10)
            wave == 10 -> next.copy(stage = stage + 1, wave = 1)
            else -> next.copy(wave = wave + 1)
        }
    }

    fun tick(ms: Long, playing: Boolean): Game {
        var next = copy(gold = gold + income * ms / 1000)
        if (!playing) return next
        // A timed-out boss must not also receive militia damage/rewards in this tick.
        if (boss && ms >= bossMs) return next.copy(bossMs = 0, remainingHp = -1.0, farming = true)
        if (boss) next = next.copy(bossMs = bossMs - ms)
        if (perks[5] > 0) next = next.strike(power * perks[5] * .01 * ms / 1000)
        return next
    }

    fun equip(index: Int): Game {
        if (index >= stage) return this
        if (arms[index] > 0) return copy(equipped = index)
        val price = weaponCost(index, balance)
        return if (gold >= price) copy(gold = gold - price, equipped = index, arms = arms.updated(index, 1)) else this
    }

    /** Same bounded, rounded-per-level quote powers the preview and the actual purchase. */
    fun upgradeOffer(amount: Int): UpgradeOffer {
        val current = arms[equipped]
        val available = (weaponLevelCap(equipped) - current).coerceAtLeast(0)
        val limit = minOf(amount.coerceAtLeast(0), available)
        if (current < 1 || limit == 0 || !gold.isFinite()) return UpgradeOffer()
        var cost = 0.0
        var levels = 0
        repeat(limit) {
            val nextCost = cost + upgradeCost(equipped, current + levels, balance)
            if (!nextCost.isFinite() || nextCost > gold) return UpgradeOffer(levels, cost)
            cost = nextCost
            levels++
        }
        return UpgradeOffer(levels, cost)
    }

    fun upgrade(amount: Int): Game {
        val offer = upgradeOffer(amount)
        if (offer.levels == 0) return this
        return copy(gold = gold - offer.cost,
            arms = arms.updated(equipped, arms[equipped] + offer.levels))
    }

    fun invest(index: Int): Game {
        val cost = shopCost(index)
        return if (stage >= businesses[index].unlock && gold >= cost)
            copy(gold = gold - cost, shops = shops.updated(index, shops[index] + 1)) else this
    }

    fun modernize(index: Int): Game {
        if (!canModernize(index)) return this
        val cost = modernizationCost(index)
        if (gold < cost) return this
        val levels = List(businesses.size) { modernLevel(it) }.updated(index, modernLevel(index) + 1)
        return copy(gold = gold - cost, modernLevels = levels, modern = levels.map { it > 0 })
    }

    fun learn(index: Int): Game = if (points > 0 && perks[index] < talents[index].limit)
        copy(perks = perks.updated(index, perks[index] + 1)) else this
}

private fun <T> List<T>.updated(index: Int, value: T) = toMutableList().apply { set(index, value) }

fun number(value: Double): String = when {
    value >= 1e15 -> "%.2e".format(java.util.Locale.US, value)
    value >= 1e12 -> "%.2fT".format(java.util.Locale.US, value / 1e12)
    value >= 1e9 -> "%.2fB".format(java.util.Locale.US, value / 1e9)
    value >= 1e6 -> "%.2fM".format(java.util.Locale.US, value / 1e6)
    value >= 1000 -> "%.2fK".format(java.util.Locale.US, value / 1000)
    value in 0.001..9.99 -> "%.1f".format(java.util.Locale.US, value).removeSuffix(".0")
    else -> value.toLong().toString()
}
