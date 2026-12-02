package com.dompetku.app.domain

import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class ThemeColorScheme(
    val bg: String,
    val surface: String,
    val surface2: String,
    val surface3: String,
    val onSurface: String,
    val onSurfaceVariant: String,
    val outline: String,
    val primary: String,
    val onPrimary: String,
    val primaryContainer: String,
    val onPrimaryContainer: String,
    val income: String,
    val onIncome: String,
    val incomeContainer: String,
    val onIncomeContainer: String,
    val incomeBorder: String,
    val expense: String,
    val onExpense: String,
    val expenseContainer: String,
    val onExpenseContainer: String,
    val expenseBorder: String,
    val transfer: String,
    val onTransfer: String,
    val transferContainer: String,
    val onTransferContainer: String,
    val transferBorder: String,
    val correction: String,
    val onCorrection: String,
    val correctionContainer: String,
    val onCorrectionContainer: String,
    val correctionBorder: String,
    val investment: String,
    val onInvestment: String,
    val investmentContainer: String,
    val onInvestmentContainer: String,
    val investmentBorder: String,
    val warn: String,
    val warnContainer: String,
    val onWarnContainer: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("bg", bg); put("surface", surface); put("surface2", surface2); put("surface3", surface3)
        put("onSurface", onSurface); put("onSurfaceVariant", onSurfaceVariant); put("outline", outline)
        put("primary", primary); put("onPrimary", onPrimary)
        put("primaryContainer", primaryContainer); put("onPrimaryContainer", onPrimaryContainer)
        put("income", income); put("onIncome", onIncome); put("incomeContainer", incomeContainer)
        put("onIncomeContainer", onIncomeContainer); put("incomeBorder", incomeBorder)
        put("expense", expense); put("onExpense", onExpense); put("expenseContainer", expenseContainer)
        put("onExpenseContainer", onExpenseContainer); put("expenseBorder", expenseBorder)
        put("transfer", transfer); put("onTransfer", onTransfer); put("transferContainer", transferContainer)
        put("onTransferContainer", onTransferContainer); put("transferBorder", transferBorder)
        put("correction", correction); put("onCorrection", onCorrection); put("correctionContainer", correctionContainer)
        put("onCorrectionContainer", onCorrectionContainer); put("correctionBorder", correctionBorder)
        put("investment", investment); put("onInvestment", onInvestment); put("investmentContainer", investmentContainer)
        put("onInvestmentContainer", onInvestmentContainer); put("investmentBorder", investmentBorder)
        put("warn", warn); put("warnContainer", warnContainer); put("onWarnContainer", onWarnContainer)
    }
}

object DesignTokens {
    const val WCAG_AA_NORMAL_TEXT = 4.5

    val LIGHT = ThemeColorScheme(
        bg = "#FAFAFA", surface = "#FFFFFF", surface2 = "#F3F4F6", surface3 = "#E5E7EB",
        onSurface = "#111827", onSurfaceVariant = "#4B5563", outline = "#E5E7EB",
        primary = "#4B5563", onPrimary = "#FFFFFF", primaryContainer = "#E5E7EB", onPrimaryContainer = "#111827",
        income = "#1E6F4E", onIncome = "#FFFFFF", incomeContainer = "#E7F4EE", onIncomeContainer = "#114732", incomeBorder = "#B7DFCD",
        expense = "#B23A3A", onExpense = "#FFFFFF", expenseContainer = "#FBECEC", onExpenseContainer = "#6E1E1E", expenseBorder = "#EBC0C0",
        transfer = "#2B5B9E", onTransfer = "#FFFFFF", transferContainer = "#EBF1FA", onTransferContainer = "#1A3761", transferBorder = "#C2D5F0",
        correction = "#465A75", onCorrection = "#FFFFFF", correctionContainer = "#EBF0F6", onCorrectionContainer = "#1E2B3D", correctionBorder = "#C5D1E0",
        investment = "#25637A", onInvestment = "#FFFFFF", investmentContainer = "#E6F2F6", onInvestmentContainer = "#123A4A", investmentBorder = "#B9D8E3",
        warn = "#7C5210", warnContainer = "#FBF3E0", onWarnContainer = "#7C5210"
    )

    val DARK = ThemeColorScheme(
        bg = "#121212", surface = "#1B1D20", surface2 = "#24272B", surface3 = "#2F333A",
        onSurface = "#F3F4F6", onSurfaceVariant = "#9CA3AF", outline = "#2F333A",
        primary = "#D1D5DB", onPrimary = "#111827", primaryContainer = "#374151", onPrimaryContainer = "#F9FAFB",
        income = "#6EE7B7", onIncome = "#062A1B", incomeContainer = "#142D23", onIncomeContainer = "#D1FAE5", incomeBorder = "#235340",
        expense = "#F29999", onExpense = "#2E0909", expenseContainer = "#351B1D", onExpenseContainer = "#FAD2D2", expenseBorder = "#693135",
        transfer = "#93B8EB", onTransfer = "#0C1D36", transferContainer = "#18263C", onTransferContainer = "#DCE8F9", transferBorder = "#2D4770",
        correction = "#A3B8D4", onCorrection = "#101A28", correctionContainer = "#202A38", onCorrectionContainer = "#E0E8F2", correctionBorder = "#3C4F69",
        investment = "#7DC4DB", onInvestment = "#0B242E", investmentContainer = "#162C36", onInvestmentContainer = "#D9EFF7", investmentBorder = "#2A5466",
        warn = "#F5D78E", warnContainer = "#332811", onWarnContainer = "#F5D78E"
    )

    fun relativeLuminance(hexColor: String): Double {
        val clean = hexColor.trim().removePrefix("#")
        require(clean.length == 6) { "Expected 6-digit hex color: $hexColor" }
        val r = clean.substring(0, 2).toInt(16) / 255.0
        val g = clean.substring(2, 4).toInt(16) / 255.0
        val b = clean.substring(4, 6).toInt(16) / 255.0
        fun lin(c: Double) = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    fun contrastRatio(fgHex: String, bgHex: String): Double {
        val l1 = relativeLuminance(fgHex); val l2 = relativeLuminance(bgHex)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    fun allTokensJson(): JSONObject = JSONObject().apply {
        put("light", LIGHT.toJson()); put("dark", DARK.toJson())
    }
}
