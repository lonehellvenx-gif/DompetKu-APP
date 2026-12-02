package com.dompetku.app.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class BudgetCalculatorTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    private fun makeResolver(iso: String): DateRangeResolver {
        val clock = Clock.fixed(ZonedDateTime.parse(iso).toInstant(), jakarta)
        return DateRangeResolver(clock = clock, zoneIdProvider = { jakarta })
    }

    @Test
    fun excludesKoreksiSaldoTransfersAndIncome_andAppliesSignColorToRemaining() {
        val resolver = makeResolver("2026-12-01T10:00:00+07:00")
        val dailyRange = resolver.resolve(Timeframe.DAILY)

        val txs = listOf(
            BudgetTxRecord("1", "expense", 85_000L, "c_food", "2026-12-01"),
            BudgetTxRecord("2", "adjustment", -500_000L, null, "2026-12-01"),
            BudgetTxRecord("3", "transfer", 1_000_000L, null, "2026-12-01"),
            BudgetTxRecord("4", "income", 5_000_000L, "c_salary", "2026-12-01")
        )

        val eval = BudgetCalculator.evaluate(
            Timeframe.DAILY,
            dailyRange,
            TimeframeBudgetConfig(overall = 100_000L, byCategory = mapOf("c_food" to 80_000L)),
            txs
        )
        assertEquals(85_000L, eval.overallSpent)
        assertEquals(15_000L, eval.overallRemaining)
        assertEquals(SignTone.POSITIVE, eval.overallRemainingSign.tone)
        assertEquals(BudgetStatus.WARNING, eval.overallStatus)
        assertEquals(SignTone.NEGATIVE, eval.categories.first().remainingSign.tone)
        assertTrue(eval.isAnyExceeded)
    }

    @Test
    fun usesDerivedSuggestionWhenTimeframeUnset_andAllowsOverride() {
        val resolver = makeResolver("2026-12-01T10:00:00+07:00")
        val yearlyRange = resolver.resolve(Timeframe.YEARLY)

        val suggested = BudgetCalculator.evaluate(
            Timeframe.YEARLY,
            yearlyRange,
            TimeframeBudgetConfig(overall = 0L),
            emptyList(),
            monthlyBaselineForSuggestion = 5_875_000L
        )
        assertTrue(suggested.isSuggestedLimit)
        assertEquals(70_500_000L, suggested.overallLimit)

        val overridden = BudgetCalculator.evaluate(
            Timeframe.YEARLY,
            yearlyRange,
            TimeframeBudgetConfig(overall = 60_000_000L),
            emptyList(),
            monthlyBaselineForSuggestion = 5_875_000L
        )
        assertFalse(overridden.isSuggestedLimit)
        assertEquals(60_000_000L, overridden.overallLimit)
    }

    @Test
    fun reactiveFlow_resetsProgressAutomaticallyOnMidnightRollover() = runTest {
        val resolver = makeResolver("2026-12-01T23:55:00+07:00")
        val tfFlow = MutableStateFlow(Timeframe.DAILY)
        val dateFlow = MutableStateFlow(LocalDate.of(2026, 12, 1))
        val cfgFlow = MutableStateFlow(mapOf(Timeframe.DAILY to TimeframeBudgetConfig(overall = 100_000L)))
        val txFlow = MutableStateFlow(listOf(BudgetTxRecord("1", "expense", 120_000L, "c_food", "2026-12-01")))

        val flow = BudgetCalculator.observe(tfFlow, dateFlow, cfgFlow, txFlow, resolver)
        assertEquals(BudgetStatus.EXCEEDED, flow.first().overallStatus)

        dateFlow.value = LocalDate.of(2026, 12, 2)
        val after = flow.first()
        assertEquals(0L, after.overallSpent)
        assertEquals(100_000L, after.overallRemaining)
        assertEquals(BudgetStatus.NORMAL, after.overallStatus)
    }

    @Test
    fun budgetVisibility_isTrueOnlyForMonthlyPreset_andFalseForCustomEvenIfOneMonthLong() {
        assertTrue(BudgetCalculator.isBudgetVisible(Timeframe.MONTHLY, isCustomRange = false))
        assertFalse(BudgetCalculator.isBudgetVisible(Timeframe.MONTHLY, isCustomRange = true))
        assertFalse(BudgetCalculator.isBudgetVisible(Timeframe.DAILY))
        assertFalse(BudgetCalculator.isBudgetVisible(Timeframe.WEEKLY))
        assertFalse(BudgetCalculator.isBudgetVisible(Timeframe.THREE_MONTHS))
        assertFalse(BudgetCalculator.isBudgetVisible(Timeframe.YEARLY))
        assertTrue(BudgetCalculator.isBudgetVisibleForKey("monthly"))
        assertFalse(BudgetCalculator.isBudgetVisibleForKey("custom"))
        assertFalse(BudgetCalculator.isBudgetVisibleForKey("daily"))
    }
}
