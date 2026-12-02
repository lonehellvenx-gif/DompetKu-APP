package com.dompetku.app.domain

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SignTone(val wireKey: String) {
    POSITIVE("positive"),
    NEGATIVE("negative"),
    NEUTRAL("neutral")
}

data class SignPalette(
    val tone: SignTone,
    val lightText: String,
    val lightContainer: String,
    val lightBorder: String,
    val darkText: String,
    val darkContainer: String,
    val darkBorder: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("tone", tone.wireKey)
        put("lightText", lightText)
        put("lightContainer", lightContainer)
        put("lightBorder", lightBorder)
        put("darkText", darkText)
        put("darkContainer", darkContainer)
        put("darkBorder", darkBorder)
    }
}

data class SignPresentation(
    val tone: SignTone,
    val signPrefix: String,
    val arrowSymbol: String,
    val palette: SignPalette
) {
    fun colorHex(isDark: Boolean): String = if (isDark) palette.darkText else palette.lightText
    fun containerHex(isDark: Boolean): String = if (isDark) palette.darkContainer else palette.lightContainer

    fun toJson(): JSONObject = JSONObject().apply {
        put("tone", tone.wireKey)
        put("signPrefix", signPrefix)
        put("arrowSymbol", arrowSymbol)
        put("palette", palette.toJson())
    }
}

data class PeriodTrendMetric(
    val deltaAmount: Long,
    val percentChange: Int?,
    val formattedPercent: String,
    val presentation: SignPresentation
)

/**
 * Single source of truth for sign-based coloring across the entire application (Work Item [3]).
 *
 * Core rule:
 * - value > 0 -> GREEN (adds / positive effect on user balance) + "+" + "▲"
 * - value < 0 -> RED   (reduces / negative effect on user balance) + "-" + "▼"
 * - value == 0 -> NEUTRAL + "" + "•"
 *
 * Ambiguous case (Spending period-over-period change):
 * By default, spending trend color follows the EFFECT ON USER BALANCE:
 *   spending UP vs previous period   -> RED (reduces balance)
 *   spending DOWN vs previous period -> GREEN (saves balance)
 * Controlled by [SPENDING_UP_IS_NEGATIVE] in this single location so it can be flipped cleanly if needed.
 */
object SignColorResolver {

    const val SPENDING_UP_IS_NEGATIVE = true

    val POSITIVE_PALETTE = SignPalette(
        tone = SignTone.POSITIVE,
        lightText = DesignTokens.LIGHT.income,
        lightContainer = DesignTokens.LIGHT.incomeContainer,
        lightBorder = DesignTokens.LIGHT.incomeBorder,
        darkText = DesignTokens.DARK.income,
        darkContainer = DesignTokens.DARK.incomeContainer,
        darkBorder = DesignTokens.DARK.incomeBorder
    )

    val NEGATIVE_PALETTE = SignPalette(
        tone = SignTone.NEGATIVE,
        lightText = DesignTokens.LIGHT.expense,
        lightContainer = DesignTokens.LIGHT.expenseContainer,
        lightBorder = DesignTokens.LIGHT.expenseBorder,
        darkText = DesignTokens.DARK.expense,
        darkContainer = DesignTokens.DARK.expenseContainer,
        darkBorder = DesignTokens.DARK.expenseBorder
    )

    val NEUTRAL_PALETTE = SignPalette(
        tone = SignTone.NEUTRAL,
        lightText = DesignTokens.LIGHT.correction,
        lightContainer = DesignTokens.LIGHT.correctionContainer,
        lightBorder = DesignTokens.LIGHT.correctionBorder,
        darkText = DesignTokens.DARK.correction,
        darkContainer = DesignTokens.DARK.correctionContainer,
        darkBorder = DesignTokens.DARK.correctionBorder
    )

    fun signColor(value: Long): SignPresentation {
        return when {
            value > 0L -> SignPresentation(
                tone = SignTone.POSITIVE,
                signPrefix = "+",
                arrowSymbol = "▲",
                palette = POSITIVE_PALETTE
            )
            value < 0L -> SignPresentation(
                tone = SignTone.NEGATIVE,
                signPrefix = "-",
                arrowSymbol = "▼",
                palette = NEGATIVE_PALETTE
            )
            else -> SignPresentation(
                tone = SignTone.NEUTRAL,
                signPrefix = "",
                arrowSymbol = "•",
                palette = NEUTRAL_PALETTE
            )
        }
    }

    /**
     * Evaluates period-over-period INCOME change.
     * Higher income than previous period -> POSITIVE (green, ▲ +X%).
     */
    fun incomeTrend(currentIncome: Long, previousIncome: Long): PeriodTrendMetric {
        val delta = currentIncome - previousIncome
        val pct = computePercent(delta, previousIncome)
        val pres = signColor(delta)
        val lbl = formatTrendPercent(pct, rawDelta = delta)
        return PeriodTrendMetric(deltaAmount = delta, percentChange = pct, formattedPercent = lbl, presentation = pres)
    }

    /**
     * Evaluates period-over-period SPENDING change.
     * Color follows balance impact when [SPENDING_UP_IS_NEGATIVE] is true:
     *   current > previous -> delta > 0 -> RED (▲ +X% spending, hurts balance)
     *   current < previous -> delta < 0 -> GREEN (▼ -X% spending, saves balance)
     */
    fun spendingTrend(currentExpense: Long, previousExpense: Long): PeriodTrendMetric {
        val rawSpendingDelta = currentExpense - previousExpense
        val balanceEffectDelta = if (SPENDING_UP_IS_NEGATIVE) -rawSpendingDelta else rawSpendingDelta
        val pct = computePercent(rawSpendingDelta, previousExpense)
        val basePres = signColor(balanceEffectDelta)
        // Arrow reflects actual direction of spending while color reflects balance impact
        val arrow = when {
            rawSpendingDelta > 0L -> "▲"
            rawSpendingDelta < 0L -> "▼"
            else -> "•"
        }
        val signPrefix = when {
            rawSpendingDelta > 0L -> "+"
            rawSpendingDelta < 0L -> "-"
            else -> ""
        }
        val pres = basePres.copy(signPrefix = signPrefix, arrowSymbol = arrow)
        val lbl = formatTrendPercent(pct, rawDelta = rawSpendingDelta)
        return PeriodTrendMetric(deltaAmount = rawSpendingDelta, percentChange = pct, formattedPercent = lbl, presentation = pres)
    }

    fun budgetRemainingSign(remaining: Long): SignPresentation = signColor(remaining)

    private fun computePercent(delta: Long, previous: Long): Int? {
        if (previous <= 0L) return null
        return ((delta.toDouble() / previous.toDouble()) * 100.0).roundToInt()
    }

    private fun formatTrendPercent(pct: Int?, rawDelta: Long): String {
        if (pct == null) return if (rawDelta == 0L) "0%" else "Baru"
        val sign = when {
            pct > 0 -> "+"
            pct < 0 -> "-"
            else -> ""
        }
        return "$sign${abs(pct)}%"
    }

    fun allTokensJson(): JSONObject = JSONObject().apply {
        put("spendingUpIsNegative", SPENDING_UP_IS_NEGATIVE)
        put("positive", POSITIVE_PALETTE.toJson())
        put("negative", NEGATIVE_PALETTE.toJson())
        put("neutral", NEUTRAL_PALETTE.toJson())
    }
}
