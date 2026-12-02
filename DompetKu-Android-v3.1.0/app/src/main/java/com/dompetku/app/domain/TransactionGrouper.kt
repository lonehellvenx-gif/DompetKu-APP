package com.dompetku.app.domain

import java.time.LocalDate

data class GroupedTxItem(
    val id: String,
    val dateIso: String,
    val timeHm: String,
    val timestampEpochMs: Long,
    val type: String,
    val amount: Long
)

data class TransactionDateGroup(
    val dateIso: String,
    val headerLabel: String, // e.g. "Sen, 30 Nov 2026"
    val dailyIncome: Long,
    val dailyExpense: Long,
    val dailyNet: Long,
    val netPresentation: SignPresentation,
    val hasCorrections: Boolean,
    val items: List<GroupedTxItem>
)

/**
 * Pure date grouper for the Transaction List screen (Work Item [10]).
 * - Groups descending by date (newest first), and within each day descending by timestampEpochMs.
 * - Prefixes every date header with the Indonesian short weekday ("Sen, 30 Nov 2026").
 * - Daily net subtotal = dailyIncome - dailyExpense (excludes internal transfers, adjustments, and investments,
 *   consistent with Work Item [6]) and is colored via [SignColorResolver.signColor].
 */
object TransactionGrouper {

    fun groupByDate(transactions: List<GroupedTxItem>): List<TransactionDateGroup> {
        if (transactions.isEmpty()) return emptyList()

        val grouped = linkedMapOf<String, MutableList<GroupedTxItem>>()
        val sortedAll = transactions.sortedWith(
            compareByDescending<GroupedTxItem> { it.dateIso }
                .thenByDescending { it.timestampEpochMs }
                .thenByDescending { it.timeHm }
        )

        for (tx in sortedAll) {
            grouped.getOrPut(tx.dateIso) { mutableListOf() }.add(tx)
        }

        return grouped.map { (dateIso, items) ->
            var inc = 0L
            var exp = 0L
            var hasCorr = false
            for (t in items) {
                when (t.type) {
                    TransactionType.INCOME.wireKey -> inc += t.amount.coerceAtLeast(0L)
                    TransactionType.EXPENSE.wireKey -> exp += t.amount.coerceAtLeast(0L)
                    TransactionType.ADJUSTMENT.wireKey -> hasCorr = true
                }
            }
            val net = inc - exp
            val header = try {
                IndonesianDateFormatter.formatWeekdayDate(LocalDate.parse(dateIso))
            } catch (_: Exception) {
                dateIso
            }
            TransactionDateGroup(
                dateIso = dateIso,
                headerLabel = header,
                dailyIncome = inc,
                dailyExpense = exp,
                dailyNet = net,
                netPresentation = SignColorResolver.signColor(net),
                hasCorrections = hasCorr,
                items = items
            )
        }
    }
}
