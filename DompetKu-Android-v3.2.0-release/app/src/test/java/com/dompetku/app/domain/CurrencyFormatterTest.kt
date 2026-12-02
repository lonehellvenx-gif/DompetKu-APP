package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CurrencyFormatterTest {

    @Test
    fun formatIdr_usesIndonesianThousandDots_andFixedMask() {
        assertEquals("Rp 0", CurrencyFormatter.formatIdr(0L))
        assertEquals("Rp 1.250.000", CurrencyFormatter.formatIdr(1_250_000L))
        assertEquals("+Rp 6.718.720", CurrencyFormatter.formatIdr(6_718_720L, showPlusSign = true))
        assertEquals("-Rp 45.500", CurrencyFormatter.formatIdr(-45_500L))
        assertEquals("Rp ••••••••", CurrencyFormatter.formatBalance(327_025_385L, isVisible = false))
        assertEquals("Rp 327.025.385", CurrencyFormatter.formatBalance(327_025_385L, isVisible = true))
    }

    @Test
    fun compactCurrencyFormatter_producesShortIndonesianLabels() {
        assertEquals("0", CompactCurrencyFormatter.format(0L))
        assertEquals("850", CompactCurrencyFormatter.format(850L))
        assertEquals("1,5rb", CompactCurrencyFormatter.format(1_500L))
        assertEquals("25rb", CompactCurrencyFormatter.format(25_000L))
        assertEquals("350rb", CompactCurrencyFormatter.format(350_000L))
        assertEquals("1,2jt", CompactCurrencyFormatter.format(1_200_000L))
        assertEquals("2jt", CompactCurrencyFormatter.format(2_000_000L))
        assertEquals("Rp 2,5M", CompactCurrencyFormatter.format(2_500_000_000L, includeCurrencyPrefix = true))
        assertEquals("-120rb", CompactCurrencyFormatter.format(-120_000L))
    }

    @Test
    fun indonesianDateFormatter_formatsWeekdayPrefixAndFullHeaderDateConsistently() {
        assertEquals("Sen, 30 Nov 2026", IndonesianDateFormatter.formatWeekdayDate(LocalDate.of(2026, 11, 30)))
        assertEquals("Sel, 01 Des 2026", IndonesianDateFormatter.formatWeekdayDate(LocalDate.of(2026, 12, 1)))
        assertEquals("Min, 06 Des 2026", IndonesianDateFormatter.formatWeekdayDate(LocalDate.of(2026, 12, 6)))
        assertEquals("Sel, 29 Feb 2028", IndonesianDateFormatter.formatWeekdayDate(LocalDate.of(2028, 2, 29)))
        assertEquals("Rabu, 2 Desember 2026", IndonesianDateFormatter.formatFullIndonesianDate(LocalDate.of(2026, 12, 2)))
        assertEquals("Selasa, 1 Desember 2026", IndonesianDateFormatter.formatFullIndonesianDate(LocalDate.of(2026, 12, 1)))
        assertEquals("Selasa, 29 Februari 2028", IndonesianDateFormatter.formatFullIndonesianDate(LocalDate.of(2028, 2, 29)))
    }

    @Test
    fun formatInputWithCursor_insertsSeparatorsAndPreservesCursor() {
        val res = CurrencyFormatter.formatInputWithCursor("1250000", cursorPos = 7)
        assertEquals("1.250.000", res.displayText)
        assertEquals(9, res.cursorPosition)
        assertEquals(1_250_000L, res.rawValue)

        val mid = CurrencyFormatter.formatInputWithCursor("1259.000", cursorPos = 4)
        assertEquals("1.259.000", mid.displayText)
        assertEquals(5, mid.cursorPosition)
        assertEquals(1_259_000L, mid.rawValue)

        val pasted = CurrencyFormatter.formatInputWithCursor("Rp 001.250.000,abc", cursorPos = 18)
        assertEquals("1.250.000", pasted.displayText)
        assertEquals(9, pasted.cursorPosition)
        assertEquals(1_250_000L, pasted.rawValue)
    }

    @Test
    fun negativeWalletBalance_parseFormatLiveCursorAndSignToggle_workForMinus250000() {
        assertEquals(-250_000L, CurrencyFormatter.parseRawAmount("-250000", allowNegative = true))
        assertEquals(-250_000L, CurrencyFormatter.parseRawAmount("-250.000", allowNegative = true))
        assertEquals(-250_000L, CurrencyFormatter.parseRawAmount("-Rp 250.000", allowNegative = true))
        assertEquals(0L, CurrencyFormatter.parseRawAmount("-0", allowNegative = true))
        assertEquals("-Rp 250.000", CurrencyFormatter.formatIdr(-250_000L))
        assertEquals("-Rp 150.000", CurrencyFormatter.formatIdr(-150_000L))

        val live = CurrencyFormatter.formatInputWithCursor("-250000", cursorPos = 7, allowNegative = true)
        assertEquals("-250.000", live.displayText)
        assertEquals(8, live.cursorPosition)
        assertEquals(-250_000L, live.rawValue)

        val toggledNeg = CurrencyFormatter.toggleSign("250.000")
        assertEquals("-250.000", toggledNeg.displayText)
        assertEquals(-250_000L, toggledNeg.rawValue)

        val toggledPos = CurrencyFormatter.toggleSign("-250.000")
        assertEquals("250.000", toggledPos.displayText)
        assertEquals(250_000L, toggledPos.rawValue)

        val toggledEmpty = CurrencyFormatter.toggleSign("")
        assertEquals("-", toggledEmpty.displayText)
        assertEquals(0L, toggledEmpty.rawValue)
    }
}
