package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class InsightEngineTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    private fun monthlyRange(): ResolvedDateRange {
        val clock = Clock.fixed(ZonedDateTime.parse("2026-11-15T10:00:00+07:00").toInstant(), jakarta)
        return DateRangeResolver(clock, { jakarta }).resolve(Timeframe.MONTHLY)
    }

    @Test
    fun emptyDataset_returnsFriendlyFallbackInsteadOfNonsense() {
        val list = InsightEngine.generate(
            range = monthlyRange(),
            currentTxs = emptyList(),
            previousTxs = emptyList(),
            pockets = emptyList(),
            activeBudgetLimit = 5_875_000L,
            today = LocalDate.of(2026, 11, 15)
        )
        assertEquals(1, list.size)
        assertEquals(InsightCategory.EMPTY_FALLBACK, list.first().category)
    }

    @Test
    fun richDataset_producesVariedDeterministicInsightsCoveringIncomeExpenseBudgetAndCorrections() {
        val cur = listOf(
            InsightTx("1", "2026-11-01", "income", 6_700_000L, "Gaji", "Bank BNI", "Gaji Bulanan"),
            InsightTx("2", "2026-11-02", "expense", 2_200_000L, "Rumah / Kos", "Bank BNI", "KOS"),
            InsightTx("3", "2026-11-05", "expense", 150_000L, "Makanan", "Tunai", "Makan"),
            InsightTx("4", "2026-11-06", "expense", 120_000L, "Makanan", "Tunai", "Makan"),
            InsightTx("5", "2026-11-07", "adjustment", -25_000L, "", "Tunai", "Koreksi saldo")
        )
        val prev = listOf(
            InsightTx("p1", "2026-10-10", "expense", 3_000_000L, "Rumah / Kos", "Bank BNI", "KOS")
        )
        val pockets = listOf(
            InsightPocket("Bank BNI", 12_000_000L),
            InsightPocket("Tunai", -50_000L)
        )

        val run1 = InsightEngine.generate(monthlyRange(), cur, prev, pockets, 5_875_000L, LocalDate.of(2026, 11, 15))
        val run2 = InsightEngine.generate(monthlyRange(), cur, prev, pockets, 5_875_000L, LocalDate.of(2026, 11, 15))

        // Deterministic ordering
        assertEquals(run1.map { it.id }, run2.map { it.id })
        // Varied insight types generated
        val cats = run1.map { it.category }.toSet()
        assertTrue(cats.size >= 7)
        assertTrue(InsightCategory.TOP_EXPENSE in cats)
        assertTrue(InsightCategory.INCOME_VS_EXPENSE in cats)
        assertTrue(InsightCategory.SAVINGS_RATE in cats)
        assertTrue(InsightCategory.TOP_INCOME_SOURCE in cats)
        assertTrue(InsightCategory.CORRECTION_NOTICE in cats)
        assertTrue(InsightCategory.NO_SPEND_STREAK in cats) // Nov 8..15 has no expenses!
    }
}
