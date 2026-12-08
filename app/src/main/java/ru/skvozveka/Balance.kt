package ru.skvozveka

import kotlin.math.ceil
import kotlin.math.pow

/**
 * Immutable inputs for the production economy. Keeping the current values here
 * makes balance experiments explicit while `Game` remains the only calculator.
 * A scenario may supply another config to its initial Game; the UI uses the
 * default config and never adapts HP to the player's live damage.
 */
data class BalanceConfig(
    val enemyBaseHp: Double = 10.0,
    val enemyGrowth: Double = 1.1,
    val rewardMultiplier: Double = .3,
    val ordinaryBossMultiplier: Double = 8.0,
    val chiefBossMultiplier: Double = 12.0,
    val rulerBossMultiplier: Double = 30.0,
    val ordinaryBossSeconds: Long = 30,
    val rulerBossSeconds: Long = 45,
    val bossRewardMultiplier: Double = 10.0,
    val weaponBasePower: Double = 3.0,
    val weaponGrowth: Double = 2.6,
    val weaponLevelStep: Double = .25,
    val weaponMilestoneMultiplier: Double = 2.0,
    val weaponCostMultiplier: Double = 25.0,
    val upgradeCostMultiplier: Double = .1,
    val upgradeGrowth: Double = 1.08,
    val heroPowerPerLevel: Double = .03,
    val collectionPowerPerWeapon: Double = .01,
    val businessCostMultiplier: Double = 40.0,
    val businessPaybackSeconds: Double = 200.0,
    val businessGrowth: Double = 1.15,
    val businessMilestone25: Double = 2.0,
    val businessMilestone50: Double = 2.0,
    val businessMilestone100: Double = 2.0,
    val modernizationIncomeMultiplier: Double = 1000.0,
    val modernizationCostMultiplier: Double = 200.0,
    val weaponLevelCaps: WeaponLevelCaps = WeaponLevelCaps.uniform(100),
    val stoneDifficultyPeak: Double = 1.0,
    val firstStageDifficultyPeak: Double = 1.0,
    val stoneUpgradeGrowth: Double? = null,
    val stoneLevelStep: Double? = null,
    val stoneMilestoneMultiplier: Double? = null,
    val chiefRewardMultiplier: Double? = null,
    val rulerRewardMultiplier: Double? = null,
)

/** Owns a defensive copy: callers cannot mutate another game's candidate limits. */
class WeaponLevelCaps(levels: List<Int>) {
    private val values = levels.toIntArray()
    init {
        require(values.size == LAST_STAGE) { "Expected $LAST_STAGE weapon limits" }
        require(values.all { it in 1..1000 }) { "Weapon limits must be between 1 and 1000" }
    }
    operator fun get(index: Int): Int = values[index]
    fun toList(): List<Int> = values.toList()
    override fun equals(other: Any?) = other is WeaponLevelCaps && values.contentEquals(other.values)
    override fun hashCode() = values.contentHashCode()
    override fun toString() = values.joinToString(prefix = "[", postfix = "]")
    companion object {
        fun uniform(level: Int) = WeaponLevelCaps(List(LAST_STAGE) { level })
    }
}

/** Stone weapons gain power more steadily; prices and damage share this curve in the model and UI. */
val defaultBalance = BalanceConfig(
    stoneDifficultyPeak = 50.0,
    stoneUpgradeGrowth = 1.12,
    stoneLevelStep = .20,
    stoneMilestoneMultiplier = 1.15,
)

fun milestones(level: Int, vararg thresholds: Int) =
    thresholds.fold(1.0) { total, threshold -> if (level >= threshold) total * 2.0 else total }

fun enemyHp(wave: Int, balance: BalanceConfig = defaultBalance) =
    balance.enemyBaseHp * balance.enemyGrowth.pow(wave.coerceAtMost(6000).toDouble())

fun reward(wave: Int, balance: BalanceConfig = defaultBalance) =
    ceil(balance.rewardMultiplier * enemyHp(wave, balance))

fun weaponCost(index: Int, balance: BalanceConfig = defaultBalance) =
    balance.weaponCostMultiplier * reward(index * 10, balance)

private const val STONE_WEAPONS = 10

fun upgradeCost(index: Int, level: Int, balance: BalanceConfig = defaultBalance): Double {
    val growth = if (index < STONE_WEAPONS) balance.stoneUpgradeGrowth ?: balance.upgradeGrowth else balance.upgradeGrowth
    return ceil(balance.upgradeCostMultiplier * weaponCost(index, balance) * growth.pow(level.toDouble()))
}

fun weaponPower(index: Int, level: Int, balance: BalanceConfig = defaultBalance): Double {
    val stone = index < STONE_WEAPONS
    val levelStep = if (stone) balance.stoneLevelStep ?: balance.weaponLevelStep else balance.weaponLevelStep
    val multiplier = if (stone) balance.stoneMilestoneMultiplier ?: balance.weaponMilestoneMultiplier else balance.weaponMilestoneMultiplier
    return balance.weaponBasePower * balance.weaponGrowth.pow(index.toDouble()) *
        (1 + levelStep * (level - 1)) * multiplier.pow(
            (if (level >= 10) 1 else 0) + (if (level >= 25) 1 else 0) +
                (if (level >= 50) 1 else 0) + (if (level >= 100) 1 else 0))
}

fun businessBase(index: Int, balance: BalanceConfig = defaultBalance) =
    balance.businessCostMultiplier * reward((businesses[index].unlock - 1) * 10, balance)

fun modernCost(era: Int, balance: BalanceConfig = defaultBalance) =
    balance.modernizationCostMultiplier * reward(era.coerceIn(0, 9) * 100, balance)

val MODERN_COST = modernCost(1) // v1 Copper price kept for source/save migration compatibility.

fun businessMilestones(count: Int, balance: BalanceConfig = defaultBalance): Double = when {
    count >= 100 -> balance.businessMilestone25 * balance.businessMilestone50 * balance.businessMilestone100
    count >= 50 -> balance.businessMilestone25 * balance.businessMilestone50
    count >= 25 -> balance.businessMilestone25
    else -> 1.0
}

