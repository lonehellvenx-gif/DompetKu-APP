package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionGrouperTest {

    @Test
    fun groupsByDateDescending_prefixesIndonesianWeekday_andExcludesCorrectionsFromDailyNet() {
        val items = listOf(
            GroupedTxItem("1", "2026-11-30", "08:00", 1000L, "expense", 20_000L),
            GroupedTxItem("2", "2026-11-30", "12:00", 2000L, "income", 100_000L),
            GroupedTxItem("3", "2026-11-30", "13:00", 3000L, "adjustment", 500_000L),
            GroupedTxItem("4", "2026-11-30", "14:00", 4000L, "transfer", 200_000L),
            GroupedTxItem("5", "2026-12-01", "09:00", 5000L, "expense", 35_000L)
        )

        val groups = TransactionGrouper.groupByDate(items)
        assertEquals(2, groups.size)

        // Newest day first: 2026-12-01
        val gDec1 = groups[0]
        assertEquals("Sel, 01 Des 2026", gDec1.headerLabel)
        assertEquals(-35_000L, gDec1.dailyNet)
        assertEquals(SignTone.NEGATIVE, gDec1.netPresentation.tone)
        assertFalse(gDec1.hasCorrections)

        // Second day: 2026-11-30 -> net = 100k - 20k = +80k (excludes 500k adjustment & 200k transfer)
        val gNov30 = groups[1]
        assertEquals("Sen, 30 Nov 2026", gNov30.headerLabel)
        assertEquals(80_000L, gNov30.dailyNet)
        assertEquals(SignTone.POSITIVE, gNov30.netPresentation.tone)
        assertTrue(gNov30.hasCorrections)
        assertEquals(listOf("4", "3", "2", "1"), gNov30.items.map { it.id })
    }
}
