package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignColorResolverTest {

    @Test
    fun signColor_mapsPositiveGreen_NegativeRed_ZeroNeutral_withArrowAndPrefix() {
        val pos = SignColorResolver.signColor(250_000L)
        assertEquals(SignTone.POSITIVE, pos.tone)
        assertEquals("+", pos.signPrefix)
        assertEquals("▲", pos.arrowSymbol)
        assertEquals(DesignTokens.LIGHT.income, pos.colorHex(isDark = false))
        assertEquals(DesignTokens.DARK.income, pos.colorHex(isDark = true))

        val neg = SignColorResolver.signColor(-120_000L)
        assertEquals(SignTone.NEGATIVE, neg.tone)
        assertEquals("-", neg.signPrefix)
        assertEquals("▼", neg.arrowSymbol)
        assertEquals(DesignTokens.LIGHT.expense, neg.colorHex(isDark = false))
        assertEquals(DesignTokens.DARK.expense, neg.colorHex(isDark = true))

        val zero = SignColorResolver.signColor(0L)
        assertEquals(SignTone.NEUTRAL, zero.tone)
        assertEquals("", zero.signPrefix)
        assertEquals("•", zero.arrowSymbol)
    }

    @Test
    fun spendingTrend_followsBalanceImpactRule() {
        // Spending increased from 1M to 1.25M (+25%) -> hurts balance -> NEGATIVE (red) with up arrow
        val up = SignColorResolver.spendingTrend(currentExpense = 1_250_000L, previousExpense = 1_000_000L)
        assertEquals(SignTone.NEGATIVE, up.presentation.tone)
        assertEquals("▲", up.presentation.arrowSymbol)
        assertEquals("+25%", up.formattedPercent)

        // Spending decreased from 1M to 920k (-8%) -> saves balance -> POSITIVE (green) with down arrow
        val down = SignColorResolver.spendingTrend(currentExpense = 920_000L, previousExpense = 1_000_000L)
        assertEquals(SignTone.POSITIVE, down.presentation.tone)
        assertEquals("▼", down.presentation.arrowSymbol)
        assertEquals("-8%", down.formattedPercent)

        // No prior baseline
        val noPrior = SignColorResolver.spendingTrend(currentExpense = 50_000L, previousExpense = 0L)
        assertNull(noPrior.percentChange)
        assertEquals("Baru", noPrior.formattedPercent)
    }

    @Test
    fun incomeTrend_higherIsPositive_lowerIsNegative() {
        val up = SignColorResolver.incomeTrend(currentIncome = 7_500_000L, previousIncome = 5_000_000L)
        assertEquals(SignTone.POSITIVE, up.presentation.tone)
        assertEquals("+50%", up.formattedPercent)

        val down = SignColorResolver.incomeTrend(currentIncome = 4_000_000L, previousIncome = 5_000_000L)
        assertEquals(SignTone.NEGATIVE, down.presentation.tone)
        assertEquals("-20%", down.formattedPercent)
    }
}
