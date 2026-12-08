package ru.skvozveka

import org.junit.Assert.*
import org.junit.Test

class UpgradeAndBossTest {
    @Test
    fun tenLevelsUseTheSumOfIndividuallyRoundedPrices() {
        val original = Game(gold = 10000.0)
        val expected = (1..10).sumOf { upgradeCost(0, it) }
        assertEquals(UpgradeOffer(10, expected), original.upgradeOffer(10))
        val bought = original.upgrade(10)
        assertEquals(11, bought.arms[0])
        assertEquals(original.gold - expected, bought.gold, 0.0)
        assertEquals(1, original.arms[0])
    }

    @Test
    fun tenBuysOnlyWhatIsAffordableAndPreviewMatchesDebit() {
        val cost = (1..3).sumOf { upgradeCost(0, it) }
        val game = Game(gold = cost + upgradeCost(0, 4) - 1)
        assertEquals(UpgradeOffer(3, cost), game.upgradeOffer(10))
        val bought = game.upgrade(10)
        assertEquals(4, bought.arms[0])
        assertEquals(game.gold - cost, bought.gold, 0.0)
        assertTrue(bought.gold < upgradeCost(0, 4))
    }

    @Test
    fun zeroInsufficientOrInvalidRequestsDoNotDebitAnything() {
        for (gold in listOf(0.0, upgradeCost(0, 1) - 1)) {
            val game = Game(gold = gold)
            for (amount in listOf(1, 10, UPGRADE_MAX)) {
                assertEquals(UpgradeOffer(), game.upgradeOffer(amount))
                assertSame(game, game.upgrade(amount))
            }
        }
        val rich = Game(gold = 10000.0)
        assertSame(rich, rich.upgrade(0))
        assertSame(rich, rich.upgrade(-10))
    }

    @Test
    fun exactFundsBuyTheLastAffordableLevel() {
        val cost = (1..7).sumOf { upgradeCost(0, it) }
        val game = Game(gold = cost)
        assertEquals(UpgradeOffer(7, cost), game.upgradeOffer(UPGRADE_MAX))
        val bought = game.upgrade(UPGRADE_MAX)
        assertEquals(8, bought.arms[0])
        assertEquals(0.0, bought.gold, 0.0)
    }

    @Test
    fun everyWeaponStopsAtItsCapAndKeepsUnusedMoney() {
        for (index in weaponContent.indices) {
            val cap = weaponContent[index].maxLevel
            val arms = List(weapons.size) { if (it == index) cap - 2 else 0 }
            val game = Game(stage = index + 1, equipped = index, arms = arms, gold = 1e60)
            val cost = upgradeCost(index, cap - 2) + upgradeCost(index, cap - 1)
            assertEquals(UpgradeOffer(2, cost), game.upgradeOffer(10))
            assertEquals(game.upgrade(10), game.upgrade(UPGRADE_MAX))
            val bought = game.upgrade(UPGRADE_MAX)
            assertEquals(cap, bought.arms[index])
            assertEquals(game.gold - cost, bought.gold, 0.0)
            assertSame(bought, bought.upgrade(UPGRADE_MAX))
        }
    }

    @Test
    fun candidateCapsAreDefensivePerGameAndDoNotReduceLegacyLevels() {
        val supplied = MutableList(LAST_STAGE) { 100 }
        supplied[0] = 2
        val config = defaultBalance.copy(weaponLevelCaps = WeaponLevelCaps(supplied))
        supplied[0] = 99 // Candidate data was already defensively copied.
        val cost = upgradeCost(0, 1, config)
        val game = Game(gold = cost * 2, balance = config)
        assertEquals(2, game.weaponLevelCap(0))
        assertEquals(UpgradeOffer(1, cost), game.upgradeOffer(UPGRADE_MAX))
        val capped = game.upgrade(UPGRADE_MAX)
        assertEquals(2, capped.arms[0])
        assertSame(capped, capped.upgrade(UPGRADE_MAX))

        val legacy = capped.copy(arms = capped.arms.toMutableList().apply { this[0] = 7 })
        assertEquals(7, legacy.arms[0])
        assertEquals(UpgradeOffer(), legacy.upgradeOffer(UPGRADE_MAX))
        assertSame(legacy, legacy.upgrade(UPGRADE_MAX))
    }
    @Test
    fun legacyAboveCapKeepsPaidLevelsAndCannotBuyMore() {
        val arms = Game().arms.toMutableList().apply { this[0] = weaponContent[0].maxLevel + 23 }
        val game = Game(arms = arms, gold = 12345.0)
        assertEquals(UpgradeOffer(), game.upgradeOffer(UPGRADE_MAX))
        assertSame(game, game.upgrade(UPGRADE_MAX))
        assertEquals(123, game.arms[0])
    }

    @Test
    fun maximumPurchaseMatchesRepeatedSinglePurchases() {
        for (gold in listOf(9.0, 100.0, 1000.0, 1e9)) {
            val original = Game(gold = gold)
            var singles = original
            repeat(weaponContent[0].maxLevel) { singles = singles.upgrade(1) }
            val bulk = original.upgrade(UPGRADE_MAX)
            assertEquals(singles.arms, bulk.arms)
            assertEquals(singles.gold, bulk.gold, 1e-5)
        }
    }

    @Test
    fun militiaAlsoStartsFirstBossWithoutCarryingDamageAcross() {
        val game = Game(defeated = 9, remainingHp = .001,
            perks = List(talents.size) { if (it == 5) 1 else 0 })
        val next = game.tick(1000, true)
        assertTrue(next.boss)
        assertFalse(next.farming)
        assertEquals(30000L, next.bossMs)
        assertEquals(next.hpMax, next.hp, 0.0)
        assertEquals(1L, next.kills)
        assertEquals(3.0, next.gold, 0.0)
    }

    @Test
    fun timeoutWithMilitiaDoesNotGrantAnExtraKillOrRestartBoss() {
        val game = Game(defeated = 10, bossMs = 1, remainingHp = .0000001,
            perks = List(talents.size) { if (it == 5) 50 else 0 })
        val next = game.tick(1000, true)
        assertFalse(next.boss)
        assertTrue(next.farming)
        assertEquals(0L, next.kills)
        assertEquals(0L, next.bosses)
        assertEquals(0.0, next.gold, 0.0)
        val farming = next.tick(100000, true)
        assertFalse(farming.boss)
        assertEquals(10, farming.defeated)
        assertTrue(farming.beginBoss().boss)
    }

    @Test
    fun bossRewardAndWaveProgressHappenOnce() {
        val boss = Game(defeated = 10).beginBoss().copy(remainingHp = .1)
        val won = boss.hit(false).first
        assertEquals(1L, won.bosses)
        assertEquals(2, won.wave)
        assertEquals(0, won.defeated)
        assertEquals(reward(0) * 10, won.gold, 0.0)
        assertFalse(won.boss)
        assertSame(won, won.beginBoss())
        assertEquals(won.gold, won.tick(100, false).gold, 0.0)
    }

    @Test
    fun tutorialStepsAreIndependentAndSkipSuppressesAllOfThem() {
        val progress = TutorialProgress().shown(TutorialStep.ATTACK).shown(TutorialStep.BOSS)
        assertFalse(progress.needs(TutorialStep.ATTACK))
        assertFalse(progress.needs(TutorialStep.BOSS))
        assertTrue(progress.needs(TutorialStep.RETRY))
        assertEquals(progress, progress.shown(TutorialStep.BOSS))
        val skipped = progress.copy(skipped = true)
        assertTrue(TutorialStep.entries.none { skipped.needs(it) })
    }
}
