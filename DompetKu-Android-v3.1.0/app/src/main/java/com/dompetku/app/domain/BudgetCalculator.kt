package com.dompetku.app.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import kotlin.math.roundToInt

enum class BudgetStatus { UNSET, NORMAL, WARNING, EXCEEDED }

data class BudgetTxRecord(
    val id: String,
    val type: String,
    val amount: Long,
    val categoryId: String?,
    val dateIso: String,
    val timestampEpochMs: Long? = null
)

data class TimeframeBudgetConfig(
    val overall: Long = 0L,
    val byCategory: Map<String, Long> = emptyMap(),
    val isSuggested: Boolean = false
)

data class CategoryBudgetProgress(
    val categoryId: String,
    val spent: Long,
    val limit: Long,
    val remaining: Long,
    val remainingSign: SignPresentation,
    val percentUsed: Int,
    val status: BudgetStatus
)

data class BudgetEvaluation(
    val timeframe: Timeframe,
    val range: ResolvedDateRange,
    val overallSpent: Long,
    val overallLimit: Long,
    val overallRemaining: Long,
    val overallRemainingSign: SignPresentation,
    val overallPercentUsed: Int,
    val overallStatus: BudgetStatus,
    val isSuggestedLimit: Boolean,
    val categories: List<CategoryBudgetProgress>
) {
    val isAnyExceeded: Boolean
        get() = overallStatus == BudgetStatus.EXCEEDED || categories.any { it.status == BudgetStatus.EXCEEDED }
}

/**
 * Pure, self-updating per-timeframe budget evaluator (Work Items [6] & [17]).
 * - Strictly evaluates only EXPENSE transactions inside the active [DateRangeResolver] window;
 *   excludes INCOME, TRANSFER, ADJUSTMENT (Koreksi Saldo), and INVESTMENT.
 * - Colors remaining/over via [SignColorResolver.budgetRemainingSign].
 * - Supports derived timeframe suggestions from the monthly budget when user has not overridden a timeframe.
 */
object BudgetCalculator {

    /**
     * T8: Budget UI, progress, indicators, and entry points are strictly visible ONLY when
     * the active timeframe is the built-in Monthly preset (never for custom ranges even if 1 month long).
     */
    fun isBudgetVisible(timeframe: Timeframe, isCustomRange: Boolean = false): Boolean {
        return timeframe == Timeframe.MONTHLY && !isCustomRange
    }

    fun isBudgetVisibleForKey(timeframeWireKey: String?): Boolean {
        return timeframeWireKey?.trim()?.lowercase() == Timeframe.MONTHLY.wireKey
    }

    fun classifyStatus(spent: Long, limit: Long): BudgetStatus {
        if (limit <= 0L) return BudgetStatus.UNSET
        if (spent > limit) return BudgetStatus.EXCEEDED
        val ratioPct = (spent.toDouble() / limit.toDouble()) * 100.0
        return if (ratioPct >= 80.0) BudgetStatus.WARNING else BudgetStatus.NORMAL
    }

    fun percentUsed(spent: Long, limit: Long): Int {
        if (limit <= 0L) return 0
        return ((spent.toDouble() / limit.toDouble()) * 100.0).roundToInt().coerceAtLeast(0)
    }

    fun resolveEffectiveConfig(
        timeframe: Timeframe,
        explicitConfig: TimeframeBudgetConfig,
        monthlyBaselineTotal: Long
    ): TimeframeBudgetConfig {
        if (explicitConfig.overall > 0L || explicitConfig.byCategory.isNotEmpty() || monthlyBaselineTotal <= 0L) {
            return explicitConfig
        }
        val derived = DefaultMonthlyBudget.deriveSuggestions(monthlyBaselineTotal)
        return TimeframeBudgetConfig(
            overall = derived.suggestedOverallFor(timeframe),
            byCategory = emptyMap(),
            isSuggested = timeframe != Timeframe.MONTHLY
        )
    }

    fun evaluate(
        timeframe: Timeframe,
        range: ResolvedDateRange,
        config: TimeframeBudgetConfig,
        transactions: List<BudgetTxRecord>,
        monthlyBaselineForSuggestion: Long = 0L
    ): BudgetEvaluation {
        val effectiveCfg = resolveEffectiveConfig(timeframe, config, monthlyBaselineForSuggestion)

        // Strictly count ONLY ordinary EXPENSE transactions (excludes Koreksi Saldo, transfer, investment, income)
        val activeExpenses = transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE.wireKey && isInRange(tx, range)
        }

        val overallSpent = activeExpenses.sumOf { it.amount.coerceAtLeast(0L) }
        val overallLimit = effectiveCfg.overall.coerceAtLeast(0L)
        val overallRemaining = overallLimit - overallSpent
        val overallPct = percentUsed(overallSpent, overallLimit)
        val overallStatus = classifyStatus(overallSpent, overallLimit)

        val spentByCategory = mutableMapOf<String, Long>()
        for (tx in activeExpenses) {
            val cid = tx.categoryId ?: continue
            spentByCategory[cid] = (spentByCategory[cid] ?: 0L) + tx.amount.coerceAtLeast(0L)
        }

        val categoryProgress = effectiveCfg.byCategory
            .filterValues { it > 0L }
            .map { (cid, limit) ->
                val spent = spentByCategory[cid] ?: 0L
                val rem = limit - spent
                CategoryBudgetProgress(
                    categoryId = cid,
                    spent = spent,
                    limit = limit,
                    remaining = rem,
                    remainingSign = SignColorResolver.budgetRemainingSign(rem),
                    percentUsed = percentUsed(spent, limit),
                    status = classifyStatus(spent, limit)
                )
            }
            .sortedByDescending { it.percentUsed }

        return BudgetEvaluation(
            timeframe = timeframe,
            range = range,
            overallSpent = overallSpent,
            overallLimit = overallLimit,
            overallRemaining = overallRemaining,
            overallRemainingSign = SignColorResolver.budgetRemainingSign(overallRemaining),
            overallPercentUsed = overallPct,
            overallStatus = overallStatus,
            isSuggestedLimit = effectiveCfg.isSuggested,
            categories = categoryProgress
        )
    }

    private fun isInRange(tx: BudgetTxRecord, range: ResolvedDateRange): Boolean {
        val ts = tx.timestampEpochMs
        if (ts != null && ts > 0L) return range.containsEpochMs(ts)
        return try {
            range.contains(LocalDate.parse(tx.dateIso))
        } catch (_: Exception) {
            false
        }
    }

    fun observe(
        timeframeFlow: Flow<Timeframe>,
        activeDateFlow: Flow<LocalDate>,
        configMapFlow: Flow<Map<Timeframe, TimeframeBudgetConfig>>,
        transactionsFlow: Flow<List<BudgetTxRecord>>,
        resolver: DateRangeResolver
    ): Flow<BudgetEvaluation> {
        return combine(timeframeFlow, activeDateFlow, configMapFlow, transactionsFlow) { tf, date, cfgMap, txs ->
            val range = resolver.resolve(tf, stepOffset = 0, anchorDate = date)
            val cfg = cfgMap[tf] ?: TimeframeBudgetConfig()
            val monthlyTotal = cfgMap[Timeframe.MONTHLY]?.overall ?: 0L
            evaluate(tf, range, cfg, txs, monthlyBaselineForSuggestion = monthlyTotal)
        }
    }
}
