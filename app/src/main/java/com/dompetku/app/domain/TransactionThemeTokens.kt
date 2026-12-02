package com.dompetku.app.domain

import org.json.JSONObject

enum class TransactionType(val wireKey: String) {
    EXPENSE("expense"),
    INCOME("income"),
    TRANSFER("transfer"),
    ADJUSTMENT("adjustment"),
    INVESTMENT("investment");

    companion object {
        fun fromWireKey(key: String?): TransactionType {
            return when (key?.lowercase()?.trim()) {
                "expense" -> EXPENSE
                "income" -> INCOME
                "transfer" -> TRANSFER
                "adjustment" -> ADJUSTMENT
                "investment" -> INVESTMENT
                else -> EXPENSE
            }
        }
    }
}

data class SemanticPalette(
    val accent: String,
    val onAccent: String,
    val container: String,
    val onContainer: String,
    val border: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("accent", accent)
        put("onAccent", onAccent)
        put("container", container)
        put("onContainer", onContainer)
        put("border", border)
    }
}

object TransactionThemeTokens {

    private fun buildMap(s: ThemeColorScheme): Map<TransactionType, SemanticPalette> = mapOf(
        TransactionType.EXPENSE to SemanticPalette(s.expense, s.onExpense, s.expenseContainer, s.onExpenseContainer, s.expenseBorder),
        TransactionType.INCOME to SemanticPalette(s.income, s.onIncome, s.incomeContainer, s.onIncomeContainer, s.incomeBorder),
        TransactionType.TRANSFER to SemanticPalette(s.transfer, s.onTransfer, s.transferContainer, s.onTransferContainer, s.transferBorder),
        TransactionType.ADJUSTMENT to SemanticPalette(s.correction, s.onCorrection, s.correctionContainer, s.onCorrectionContainer, s.correctionBorder),
        TransactionType.INVESTMENT to SemanticPalette(s.investment, s.onInvestment, s.investmentContainer, s.onInvestmentContainer, s.investmentBorder)
    )

    private val lightPalettes: Map<TransactionType, SemanticPalette> = buildMap(DesignTokens.LIGHT)
    private val darkPalettes: Map<TransactionType, SemanticPalette> = buildMap(DesignTokens.DARK)

    fun paletteFor(type: TransactionType, isDark: Boolean): SemanticPalette {
        val table = if (isDark) darkPalettes else lightPalettes
        return table[type] ?: table.getValue(TransactionType.EXPENSE)
    }

    fun allPalettesJson(): JSONObject = JSONObject().apply {
        put("light", JSONObject().apply { lightPalettes.forEach { (k, v) -> put(k.wireKey, v.toJson()) } })
        put("dark", JSONObject().apply { darkPalettes.forEach { (k, v) -> put(k.wireKey, v.toJson()) } })
    }
}
