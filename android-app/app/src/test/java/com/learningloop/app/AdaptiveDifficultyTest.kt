package com.learningloop.app

import com.learningloop.app.engine.AdaptiveDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ???????:??????????
 * ????????????
 */
class AdaptiveDifficultyTest {

    @Test
    fun emptyHistoryStartsAtDefault() {
        val e = AdaptiveDifficulty.targetTier(emptyList())
        assertEquals(AdaptiveDifficulty.DEFAULT_TIER, e.targetTier)
        assertEquals(0, e.correctStreak)
    }

    @Test
    fun threeCorrectRaisesOneTier() {
        assertEquals(3, AdaptiveDifficulty.targetTier(listOf(true, true, true)).targetTier)
    }

    @Test
    fun sixCorrectRaisesTwoTiers() {
        assertEquals(4, AdaptiveDifficulty.targetTier(List(6) { true }).targetTier)
    }

    @Test
    fun nineCorrectReachesTopTier() {
        assertEquals(5, AdaptiveDifficulty.targetTier(List(9) { true }).targetTier)
    }

    @Test
    fun anyWrongInRecentThreeLowersDifficulty() {
        val e = AdaptiveDifficulty.targetTier(listOf(true, false, true, true, true))
        assertEquals(1, e.targetTier)
        assertTrue(e.lowered)
    }

    @Test
    fun wrongThenOneCorrectStillStaysLowUntilThreeInARow() {
        assertEquals(1, AdaptiveDifficulty.targetTier(listOf(true, false, true)).targetTier)
        assertEquals(2, AdaptiveDifficulty.targetTier(listOf(true, true)).targetTier)
    }
}
