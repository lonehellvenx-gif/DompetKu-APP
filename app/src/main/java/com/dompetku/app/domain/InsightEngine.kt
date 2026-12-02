package com.dompetku.app.domain

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

enum class InsightCategory(val wireKey: String) {
    TOP_EXPENSE("top_expense"),
    INCOME_VS_EXPENSE("income_vs_expense"),
    SAVINGS_RATE("savings_rate"),
    PERIOD_CHANGE("period_change"),
    TOP_INCOME_SOURCE("top_income_source"),
    BUSIEST_WEEKDAY("busiest_weekday"),
    LARGEST_TX("largest_tx"),
    BUDGET_FORECAST("budget_forecast"),
    POCKET_HIGHLIGHT("pocket_highlight"),
    NO_SPEND_STREAK("no_spend_streak"),
    CORRECTION_NOTICE("correction_notice"),
    EMPTY_FALLBACK("empty_fallback")
}

data class InsightTx(
    val id: String,
    val dateIso: String,
    val type: String,
    val amount: Long,
    val categoryName: String,
    val pocketName: String,
    val note: String
)

data class InsightPocket(
    val name: String,
    val balance: Long,
    val archived: Boolean = false
)

data class GeneratedInsight(
    val id: String,
    val category: InsightCategory,
    val icon: String,
    val title: String,
    val body: String,
    val tone: SignTone
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("category", category.wireKey)
        put("icon", icon)
        put("title", title)
        put("body", body)
        put("tone", tone.wireKey)
    }
}

/**
 * Pure, deterministic multi-type financial insight generator (Work Item [11]).
 * Produces varied insights covering spending, income, savings rate, period trends,
 * weekday patterns, large outliers, budget overrun forecast, no-spend streaks, pocket highlights,
 * and balance corrections. Always uses [CurrencyFormatter] and [SignColorResolver].
 */
object InsightEngine {

    fun generate(
        range: ResolvedDateRange,
        currentTxs: List<InsightTx>,
        previousTxs: List<InsightTx>,
        pockets: List<InsightPocket>,
        activeBudgetLimit: Long,
        today: LocalDate,
        refreshSeed: Long = 0L
    ): List<GeneratedInsight> {
        val insights = mutableListOf<GeneratedInsight>()

        val expenses = currentTxs.filter { it.type == TransactionType.EXPENSE.wireKey }
        val incomes = currentTxs.filter { it.type == TransactionType.INCOME.wireKey }
        val corrections = currentTxs.filter { it.type == TransactionType.ADJUSTMENT.wireKey }

        val totalExp = expenses.sumOf { it.amount.coerceAtLeast(0L) }
        val totalInc = incomes.sumOf { it.amount.coerceAtLeast(0L) }
        val prevExp = previousTxs.filter { it.type == TransactionType.EXPENSE.wireKey }.sumOf { it.amount.coerceAtLeast(0L) }
        val net = totalInc - totalExp

        if (expenses.isEmpty() && incomes.isEmpty() && corrections.isEmpty()) {
            return listOf(
                GeneratedInsight(
                    id = "ins_empty",
                    category = InsightCategory.EMPTY_FALLBACK,
                    icon = "✨",
                    title = "Siap Mencatat",
                    body = "Belum ada transaksi pada periode ${range.label}. Ketuk + Catat untuk mulai melacak arus kas Anda.",
                    tone = SignTone.NEUTRAL
                )
            )
        }

        // 1. Biggest expense category
        if (expenses.isNotEmpty() && totalExp > 0L) {
            val topCat = expenses.groupBy { it.categoryName.ifBlank { "Lainnya" } }
                .mapValues { (_, list) -> list.sumOf { it.amount } }
                .maxByOrNull { it.value }
            if (topCat != null && topCat.value > 0L) {
                val pct = ((topCat.value.toDouble() / totalExp.toDouble()) * 100.0).roundToInt()
                insights.add(
                    GeneratedInsight(
                        id = "ins_top_exp",
                        category = InsightCategory.TOP_EXPENSE,
                        icon = "🔥",
                        title = "Pengeluaran Terbesar",
                        body = "Kategori ${topCat.key} menyumbang $pct% pengeluaran (${CurrencyFormatter.formatIdr(topCat.value)}).",
                        tone = SignTone.NEGATIVE
                    )
                )
            }
        }

        // 2. Income vs Expense & Surplus/Deficit
        if (totalInc > 0L || totalExp > 0L) {
            val sign = SignColorResolver.signColor(net)
            val label = if (net >= 0L) "Surplus" else "Defisit"
            insights.add(
                GeneratedInsight(
                    id = "ins_inc_vs_exp",
                    category = InsightCategory.INCOME_VS_EXPENSE,
                    icon = if (net >= 0L) "📈" else "📉",
                    title = "$label Periode Ini",
                    body = "${sign.arrowSymbol} $label ${sign.signPrefix}${CurrencyFormatter.formatIdr(abs(net))} (Masuk ${CurrencyFormatter.formatIdr(totalInc)} vs Keluar ${CurrencyFormatter.formatIdr(totalExp)}).",
                    tone = sign.tone
                )
            )
        }

        // 3. Savings rate (when income > 0)
        if (totalInc > 0L) {
            val rate = ((net.toDouble() / totalInc.toDouble()) * 100.0).roundToInt()
            val tone = when {
                rate >= 20 -> SignTone.POSITIVE
                rate < 0 -> SignTone.NEGATIVE
                else -> SignTone.NEUTRAL
            }
            val body = if (rate >= 0) {
                "Rasio tabungan Anda $rate% dari pemasukan (${CurrencyFormatter.formatIdr(net)} tersimpan)."
            } else {
                "Pengeluaran melebihi pemasukan sebesar ${abs(rate)}% pada periode ini."
            }
            insights.add(
                GeneratedInsight(
                    id = "ins_savings",
                    category = InsightCategory.SAVINGS_RATE,
                    icon = "🏦",
                    title = "Rasio Tabungan",
                    body = body,
                    tone = tone
                )
            )
        }

        // 4. Period-over-period spending trend
        if (prevExp > 0L && totalExp > 0L) {
            val trend = SignColorResolver.spendingTrend(totalExp, prevExp)
            val verb = if (trend.deltaAmount > 0L) "naik" else if (trend.deltaAmount < 0L) "turun" else "sama"
            insights.add(
                GeneratedInsight(
                    id = "ins_period_delta",
                    category = InsightCategory.PERIOD_CHANGE,
                    icon = if (trend.presentation.tone == SignTone.POSITIVE) "🌿" else "⚡",
                    title = "Banding Periode Lalu",
                    body = "${trend.presentation.arrowSymbol} Pengeluaran $verb ${trend.formattedPercent} (${CurrencyFormatter.formatIdr(abs(trend.deltaAmount))}) dibanding periode sebelumnya.",
                    tone = trend.presentation.tone
                )
            )
        }

        // 5. Top income source
        if (incomes.isNotEmpty() && totalInc > 0L) {
            val topInc = incomes.groupBy { it.categoryName.ifBlank { "Pemasukan" } }
                .mapValues { (_, list) -> list.sumOf { it.amount } }
                .maxByOrNull { it.value }
            if (topInc != null) {
                val pct = ((topInc.value.toDouble() / totalInc.toDouble()) * 100.0).roundToInt()
                insights.add(
                    GeneratedInsight(
                        id = "ins_top_inc",
                        category = InsightCategory.TOP_INCOME_SOURCE,
                        icon = "💼",
                        title = "Sumber Pemasukan Utama",
                        body = "${topInc.key} menjadi penyumbang terbesar: +${CurrencyFormatter.formatIdr(topInc.value)} ($pct%).",
                        tone = SignTone.POSITIVE
                    )
                )
            }
        }

        // 6. Busiest spending weekday (when spanning >= 3 days and >= 3 expenses)
        val totalDaysInRange = ChronoUnit.DAYS.between(range.startDate, range.endDate) + 1L
        if (totalDaysInRange >= 3L && expenses.size >= 3) {
            val byWeekday = mutableMapOf<DayOfWeek, Long>()
            for (e in expenses) {
                try {
                    val dow = LocalDate.parse(e.dateIso).dayOfWeek
                    byWeekday[dow] = (byWeekday[dow] ?: 0L) + e.amount
                } catch (_: Exception) {}
            }
            val peakDay = byWeekday.maxByOrNull { it.value }
            if (peakDay != null) {
                val wdName = IndonesianDateFormatter.fullWeekday(peakDay.key)
                insights.add(
                    GeneratedInsight(
                        id = "ins_weekday",
                        category = InsightCategory.BUSIEST_WEEKDAY,
                        icon = "📅",
                        title = "Hari Paling Boros",
                        body = "Pengeluaran tertinggi terjadi di hari $wdName (${CurrencyFormatter.formatIdr(peakDay.value)}).",
                        tone = SignTone.NEUTRAL
                    )
                )
            }
        }

        // 7. Largest / unusual expense transaction
        if (expenses.size >= 2) {
            val avg = totalExp.toDouble() / expenses.size.toDouble()
            val biggest = expenses.maxByOrNull { it.amount }
            if (biggest != null && biggest.amount.toDouble() >= avg * 1.8 && biggest.amount >= 50_000L) {
                val label = biggest.note.ifBlank { biggest.categoryName }
                insights.add(
                    GeneratedInsight(
                        id = "ins_largest_tx",
                        category = InsightCategory.LARGEST_TX,
                        icon = "🔎",
                        title = "Transaksi Terbesar",
                        body = "\"$label\" sebesar -${CurrencyFormatter.formatIdr(biggest.amount)} jauh di atas rata-rata transaksi (${CurrencyFormatter.formatIdr(avg.toLong())}).",
                        tone = SignTone.NEGATIVE
                    )
                )
            }
        }

        // 8. Budget pace forecast
        if (activeBudgetLimit > 0L && totalExp > 0L && totalDaysInRange > 1L) {
            val clampedToday = when {
                today.isBefore(range.startDate) -> range.startDate
                today.isAfter(range.endDate) -> range.endDate
                else -> today
            }
            val elapsedDays = (ChronoUnit.DAYS.between(range.startDate, clampedToday) + 1L).coerceAtLeast(1L)
            val dailyPace = totalExp.toDouble() / elapsedDays.toDouble()
            if (totalExp > activeBudgetLimit) {
                insights.add(
                    GeneratedInsight(
                        id = "ins_budget_over",
                        category = InsightCategory.BUDGET_FORECAST,
                        icon = "🚨",
                        title = "Anggaran Terlampaui",
                        body = "Pengeluaran sudah melewati anggaran sebesar -${CurrencyFormatter.formatIdr(totalExp - activeBudgetLimit)}.",
                        tone = SignTone.NEGATIVE
                    )
                )
            } else if (dailyPace > 0.0 && elapsedDays < totalDaysInRange) {
                val projectedTotal = (dailyPace * totalDaysInRange).toLong()
                if (projectedTotal > activeBudgetLimit) {
                    val daysToExceed = ((activeBudgetLimit - totalExp).toDouble() / dailyPace).toLong().coerceAtLeast(1L)
                    val exceedDate = clampedToday.plusDays(daysToExceed)
                    insights.add(
                        GeneratedInsight(
                            id = "ins_budget_pace",
                            category = InsightCategory.BUDGET_FORECAST,
                            icon = "⏳",
                            title = "Prediksi Anggaran",
                            body = "Dengan laju ${CurrencyFormatter.formatIdr(dailyPace.toLong())}/hari, anggaran berisiko habis pada ${IndonesianDateFormatter.formatWeekdayDate(exceedDate)}.",
                            tone = SignTone.NEGATIVE
                        )
                    )
                } else {
                    insights.add(
                        GeneratedInsight(
                            id = "ins_budget_safe",
                            category = InsightCategory.BUDGET_FORECAST,
                            icon = "✅",
                            title = "Laju Anggaran Aman",
                            body = "Proyeksi akhir periode ${CurrencyFormatter.formatIdr(projectedTotal)} masih di bawah batas ${CurrencyFormatter.formatIdr(activeBudgetLimit)}.",
                            tone = SignTone.POSITIVE
                        )
                    )
                }
            }
        }

        // 9. No-spend streak (within multi-day periods up to today)
        if (totalDaysInRange >= 3L && !today.isBefore(range.startDate)) {
            val expenseDates = expenses.map { it.dateIso }.toSet()
            val endCheck = if (today.isAfter(range.endDate)) range.endDate else today
            var streak = 0
            var cursor = endCheck
            while (!cursor.isBefore(range.startDate) && streak < 60) {
                val iso = cursor.toString()
                if (iso in expenseDates) break
                streak++
                cursor = cursor.minusDays(1)
            }
            if (streak >= 2) {
                insights.add(
                    GeneratedInsight(
                        id = "ins_nospend",
                        category = InsightCategory.NO_SPEND_STREAK,
                        icon = "🏆",
                        title = "Rekor Tanpa Pengeluaran",
                        body = "Mantap! Anda mencatat $streak hari berturut-turut tanpa pengeluaran hingga ${DateRangeResolver.formatDayMonthYear(endCheck)}.",
                        tone = SignTone.POSITIVE
                    )
                )
            }
        }

        // 10. Pocket balance highlight
        val activePockets = pockets.filter { !it.archived }
        val negativePocket = activePockets.firstOrNull { it.balance < 0L }
        if (negativePocket != null) {
            insights.add(
                GeneratedInsight(
                    id = "ins_pocket_neg",
                    category = InsightCategory.POCKET_HIGHLIGHT,
                    icon = "👛",
                    title = "Cek Saldo Kantong",
                    body = "Kantong ${negativePocket.name} bersaldo negatif (${CurrencyFormatter.formatIdr(negativePocket.balance)}). Gunakan Edit Saldo untuk penyesuaian.",
                    tone = SignTone.NEGATIVE
                )
            )
        } else {
            val topPocket = activePockets.maxByOrNull { it.balance }
            if (topPocket != null && topPocket.balance > 0L) {
                insights.add(
                    GeneratedInsight(
                        id = "ins_pocket_top",
                        category = InsightCategory.POCKET_HIGHLIGHT,
                        icon = "👛",
                        title = "Kantong Terbesar",
                        body = "Saldo tertinggi berada di ${topPocket.name} (${CurrencyFormatter.formatIdr(topPocket.balance)}).",
                        tone = SignTone.POSITIVE
                    )
                )
            }
        }

        // 11. Balance corrections event notice
        if (corrections.isNotEmpty()) {
            val netCorr = corrections.sumOf { it.amount }
            val sign = SignColorResolver.signColor(netCorr)
            insights.add(
                GeneratedInsight(
                    id = "ins_corrections",
                    category = InsightCategory.CORRECTION_NOTICE,
                    icon = "⚖️",
                    title = "Aktivitas Koreksi Saldo",
                    body = "Terdapat ${corrections.size} koreksi saldo (${sign.signPrefix}${CurrencyFormatter.formatIdr(abs(netCorr))}); dikecualikan dari statistik belanja.",
                    tone = SignTone.NEUTRAL
                )
            )
        }

        if (insights.size <= 1) return insights

        // Deterministic shuffle per period & refreshSeed while keeping item 0 informative
        val seed = (range.startIso + "|" + range.endIso + "|" + refreshSeed).hashCode().toLong()
        val head = insights.first()
        val tail = insights.drop(1).shuffled(Random(seed))
        return listOf(head) + tail
    }

    fun toJsonArray(items: List<GeneratedInsight>): JSONArray = JSONArray().apply {
        items.forEach { put(it.toJson()) }
    }
}
