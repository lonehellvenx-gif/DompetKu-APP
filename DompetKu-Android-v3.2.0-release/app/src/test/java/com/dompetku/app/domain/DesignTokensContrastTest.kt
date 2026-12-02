package com.dompetku.app.domain

import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTokensContrastTest {
    private fun checkAa(label: String, fg: String, bg: String) {
        val r = DesignTokens.contrastRatio(fg, bg)
        assertTrue("WCAG AA fail $label ($fg on $bg): %.2f < 4.5".format(r), r >= DesignTokens.WCAG_AA_NORMAL_TEXT)
    }

    @Test
    fun lightAndDarkSchemes_passWcagAaIncludingDarkInsightContainers() {
        for ((tag, s) in listOf("Light" to DesignTokens.LIGHT, "Dark" to DesignTokens.DARK)) {
            checkAa("$tag onSurface/bg", s.onSurface, s.bg)
            checkAa("$tag onSurface/surface", s.onSurface, s.surface)
            checkAa("$tag onSurfaceVariant/surface", s.onSurfaceVariant, s.surface)
            checkAa("$tag onPrimary/primary", s.onPrimary, s.primary)
            checkAa("$tag onPrimaryContainer/primaryContainer", s.onPrimaryContainer, s.primaryContainer)
            checkAa("$tag onIncomeContainer/incomeContainer", s.onIncomeContainer, s.incomeContainer)
            checkAa("$tag onExpenseContainer/expenseContainer", s.onExpenseContainer, s.expenseContainer)
            checkAa("$tag onTransferContainer/transferContainer", s.onTransferContainer, s.transferContainer)
            checkAa("$tag onCorrectionContainer/correctionContainer", s.onCorrectionContainer, s.correctionContainer)
            checkAa("$tag onWarnContainer/warnContainer", s.onWarnContainer, s.warnContainer)
        }
    }
}
