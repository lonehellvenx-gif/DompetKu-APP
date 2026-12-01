package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultMonthlyBudgetTest {

    @Test
    fun default13Lines_sumToExact5_875_000_andCategoryRollupMatchesTotal() {
        val lines = DefaultMonthlyBudget.defaultLines()
        assertEquals(13, lines.size)
        assertEquals(5_875_000L, DefaultMonthlyBudget.totalOf(lines))

        val rollup = DefaultMonthlyBudget.categoryRollup(lines)
        assertEquals(5_875_000L, rollup.values.sum())
        assertEquals(2_200_000L, rollup["c_ck_33"]) // KOS
        assertEquals(975_000L, rollup["c_food"])    // 575k + 400k
        assertEquals(550_000L, rollup["c_shop"])    // 500k + 50k Galon Air
        assertEquals(200_000L, rollup["c_fun"])     // 100k Genshin + 100k HSR
        assertEquals(800_000L, rollup["c_ck_17"])   // Jajan
    }

    @Test
    fun derivedSuggestions_scaleCorrectlyFromMonthlyTotal() {
        val d = DefaultMonthlyBudget.deriveSuggestions(5_875_000L)
        assertEquals(5_875_000L, d.monthlyTotal)
        assertEquals(70_500_000L, d.yearlySuggested)
        assertEquals(17_625_000L, d.threeMonthsSuggested)
        assertEquals(1_468_750L, d.weeklySuggested)
        assertEquals(195_833L, d.dailySuggested)
    }

    @Test
    fun seedingGuard_neverOverwritesCustomizedMonthlyBudget() {
        assertTrue(DefaultMonthlyBudget.isUnmodifiedPlaceholderMonthly(0L, customizedFlag = false))
        assertTrue(DefaultMonthlyBudget.isUnmodifiedPlaceholderMonthly(4_500_000L, customizedFlag = false))
        assertFalse(DefaultMonthlyBudget.isUnmodifiedPlaceholderMonthly(6_000_000L, customizedFlag = false))
        assertFalse(DefaultMonthlyBudget.isUnmodifiedPlaceholderMonthly(4_500_000L, customizedFlag = true))
    }
}
