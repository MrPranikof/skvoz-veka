package ru.skvozveka

import kotlin.math.ceil
import kotlin.math.pow
import org.junit.Assert.*
import org.junit.Test

class BalanceConfigTest {
    @Test
    fun shippedOpeningAndLaterWeaponsUseTheirRespectiveCurves() {
        for (wave in 0..999) {
            val hp = 10 * 1.1.pow(wave)
            assertEquals(hp, enemyHp(wave), 0.0)
            assertEquals(ceil(.3 * hp), reward(wave), 0.0)
        }
        for (index in 0..99) for (level in listOf(1, 9, 10, 24, 25, 49, 50, 99, 100, 123)) {
            val price = 25 * ceil(.3 * (10 * 1.1.pow(index * 10)))
            val stone = index < 10
            val multiplier = (if (stone) 1.15 else 2.0).pow(listOf(10, 25, 50, 100).count { level >= it })
            val upgradeGrowth = if (stone) 1.12 else 1.08
            val levelStep = if (stone) .20 else .25
            assertEquals(price, weaponCost(index), 0.0)
            assertEquals(ceil(.1 * price * upgradeGrowth.pow(level)), upgradeCost(index, level), 0.0)
            assertEquals(3 * 2.6.pow(index) * (1 + levelStep * (level - 1)) * multiplier,
                weaponPower(index, level), 0.0)
        }
    }

    @Test
    fun firstStageBuildsDifficultyBeforeUnlockingStageTwo() {
        val candidate = defaultBalance.copy(firstStageDifficultyPeak = 5.0)
        val early = Game(balance = candidate)
        val late = Game(wave = 10, balance = candidate)
        val next = Game(stage = 2, balance = candidate)
        assertEquals(10.0, early.normalHpMax, 0.0)
        assertEquals(5 * enemyHp(9), late.normalHpMax, .000001)
        assertTrue(next.normalHpMax > late.normalHpMax)
        val chief = late.copy(defeated = 10).beginBoss()
        assertEquals(2 * 12 * enemyHp(9), chief.hpMax, .000001)
        assertEquals(45_000L, chief.bossMs)
    }

    @Test
    fun stoneDifficultyPeaksOnStageThreeAndTapersByCopperAge() {
        val early = Game(stage = 3)
        val old = early.copy(balance = defaultBalance.copy(stoneDifficultyPeak = 1.0))
        val previous = early.copy(balance = defaultBalance.copy(stoneDifficultyPeak = 10.0))
        assertEquals(old.hpMax * 50, early.hpMax, .000001)
        assertEquals(previous.hpMax * 5, early.hpMax, .000001)
        assertEquals(old.victoryQuote(), early.victoryQuote())
        val boss = early.copy(defeated = 10).beginBoss()
        assertEquals(early.hpMax * 1.25, boss.hpMax, .000001)
        assertEquals(45_000L, boss.bossMs)
        assertEquals(enemyHp(100), Game(stage = 11).hpMax, 0.0)
    }

    @Test
    fun candidateIsLocalAndSurvivesCopiesWithoutChangingAnotherGame() {
        val baseline = Game()
        val candidate = baseline.copy(balance = defaultBalance.copy(enemyBaseHp = 20.0))
        assertEquals(10.0, baseline.hpMax, 0.0)
        assertEquals(20.0, candidate.hpMax, 0.0)
        assertEquals(candidate.balance, candidate.hit(false).first.tick(100, true).balance)
        assertEquals(defaultBalance, Game().balance)
    }

    @Test
    fun candidateBossHealthTimerAndRewardUseTheSameConfig() {
        val config = defaultBalance.copy(ordinaryBossMultiplier = 16.0,
            ordinaryBossSeconds = 40, bossRewardMultiplier = 15.0)
        val boss = Game(defeated = 10, balance = config).beginBoss()
        assertEquals(160.0, boss.hpMax, 0.0)
        assertEquals(40000L, boss.bossMs)
        val won = boss.copy(remainingHp = .1).hit(false).first
        assertEquals(45.0, won.gold, 0.0)
        assertEquals(1L, won.bosses)
    }

    @Test
    fun candidateBulkPreviewAndPurchaseUseCandidatePrices() {
        val game = Game(gold = 100.0, balance = defaultBalance.copy(upgradeCostMultiplier = .2))
        val offer = game.upgradeOffer(10)
        assertTrue(offer.levels > 0)
        val bought = game.upgrade(10)
        assertEquals(game.gold - offer.cost, bought.gold, 0.0)
        assertEquals(game.arms[0] + offer.levels, bought.arms[0])
        assertEquals((1 until bought.arms[0]).sumOf { upgradeCost(0, it, game.balance) }, offer.cost, 0.0)
    }

    @Test
    fun candidateCityIncomePricesModernizationAndOfflineUseCandidateConfig() {
        val config = defaultBalance.copy(businessPaybackSeconds = 100.0,
            businessGrowth = 1.2, modernizationIncomeMultiplier = 100.0)
        val town = Game(stage = 11, gold = 1e20, balance = config).invest(0)
        assertEquals(businessBase(0, config) / 100, town.income, 0.0)
        assertEquals(ceil(businessBase(0, config) * 1.2), town.shopCost(0), 0.0)
        assertEquals(town.income * 100, town.modernize(0).income, 1e-9)
        assertEquals(town.income * 14400, town.offline(1e9), 1e-9)
    }

    @Test
    fun victoryQuoteUsesDistinctChiefAndRulerMultipliersAndNullsKeepLegacyReward() {
        val distinct = defaultBalance.copy(bossRewardMultiplier = 10.0,
            chiefRewardMultiplier = 20.0, rulerRewardMultiplier = 30.0)
        val ordinary = Game(stage = 2, wave = 1, defeated = 10, balance = distinct).beginBoss()
        val chief = Game(stage = 2, wave = 10, defeated = 10, balance = distinct).beginBoss()
        val ruler = Game(stage = 10, wave = 10, defeated = 10, balance = distinct).beginBoss()
        assertEquals(reward(ordinary.waveIndex, distinct) * 10, ordinary.victoryQuote().gold, 0.0)
        assertEquals(reward(chief.waveIndex, distinct) * 20, chief.victoryQuote().gold, 0.0)
        assertEquals(reward(ruler.waveIndex, distinct) * 30, ruler.victoryQuote().gold, 0.0)
        assertEquals(5L * ordinary.stage, ordinary.victoryQuote().xp)
        assertEquals(20L * chief.stage, chief.victoryQuote().xp)
        assertEquals(100L * ruler.stage, ruler.victoryQuote().xp)

        val legacyChief = chief.copy(balance = defaultBalance.copy(bossRewardMultiplier = 17.0))
        val legacyRuler = ruler.copy(balance = defaultBalance.copy(bossRewardMultiplier = 17.0))
        assertEquals(reward(legacyChief.waveIndex) * 17, legacyChief.victoryQuote().gold, 0.0)
        assertEquals(reward(legacyRuler.waveIndex) * 17, legacyRuler.victoryQuote().gold, 0.0)

        for (encounter in listOf(ordinary, chief, ruler)) {
            val quote = encounter.victoryQuote()
            val won = encounter.copy(remainingHp = .1).hit(false).first
            assertEquals(quote.gold, won.gold, 0.0)
            assertEquals(1L, won.bosses)
        }
    }
}
