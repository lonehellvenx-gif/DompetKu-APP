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

    private val lightPalettes: Map<TransactionType, SemanticPalette> = mapOf(
        TransactionType.EXPENSE to SemanticPalette("#C62828", "#FFFFFF", "#FDECEC", "#7F1D1D", "#F5B8B8"),
        TransactionType.INCOME to SemanticPalette("#157A4B", "#FFFFFF", "#E5F7EE", "#064E3B", "#A7E3C6"),
        TransactionType.TRANSFER to SemanticPalette("#1D4ED8", "#FFFFFF", "#EBF2FF", "#1E3A8A", "#B8D0FE"),
        TransactionType.ADJUSTMENT to SemanticPalette("#475569", "#FFFFFF", "#EEF2F6", "#1E293B", "#CBD5E1"),
        TransactionType.INVESTMENT to SemanticPalette("#0369A1", "#FFFFFF", "#E0F2FE", "#0C4A6E", "#BAE6FD")
    )

    private val darkPalettes: Map<TransactionType, SemanticPalette> = mapOf(
        TransactionType.EXPENSE to SemanticPalette("#F87171", "#2D0608", "#3B181C", "#FECACA", "#7F2A30"),
        TransactionType.INCOME to SemanticPalette("#4ADE80", "#032814", "#133322", "#BBF7D0", "#1F5D3D"),
        TransactionType.TRANSFER to SemanticPalette("#60A5FA", "#081B38", "#152847", "#DBEAFE", "#254B85"),
        TransactionType.ADJUSTMENT to SemanticPalette("#94A3B8", "#0F172A", "#242E3B", "#E2E8F0", "#475569"),
        TransactionType.INVESTMENT to SemanticPalette("#38BDF8", "#042233", "#0F2F44", "#E0F2FE", "#1D5A7F")
    )

    fun paletteFor(type: TransactionType, isDark: Boolean): SemanticPalette {
        val table = if (isDark) darkPalettes else lightPalettes
        return table[type] ?: table.getValue(TransactionType.EXPENSE)
    }

    fun allPalettesJson(): JSONObject = JSONObject().apply {
        put("light", JSONObject().apply { lightPalettes.forEach { (k, v) -> put(k.wireKey, v.toJson()) } })
        put("dark", JSONObject().apply { darkPalettes.forEach { (k, v) -> put(k.wireKey, v.toJson()) } })
    }
}
