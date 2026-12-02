package com.dompetku.app.domain

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToLong

data class MonthlyBudgetLine(
    val id: String,
    val activity: String,
    val categoryId: String,
    val subcategoryName: String,
    val qty: Int,
    val unitPrice: Long
) {
    val amount: Long get() = qty.coerceAtLeast(0).toLong() * unitPrice.coerceAtLeast(0L)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("activity", activity)
        put("categoryId", categoryId)
        put("subcategoryName", subcategoryName)
        put("qty", qty)
        put("unitPrice", unitPrice)
        put("amount", amount)
    }

    companion object {
        fun fromJson(obj: JSONObject?): MonthlyBudgetLine? {
            if (obj == null) return null
            val activity = obj.optString("activity", "").trim()
            if (activity.isBlank()) return null
            val qty = obj.optInt("qty", 1).coerceAtLeast(0)
            val unitPrice = obj.optLong("unitPrice", obj.optLong("amount", 0L)).coerceAtLeast(0L)
            return MonthlyBudgetLine(
                id = obj.optString("id", "bl_${activity.hashCode()}"),
                activity = activity,
                categoryId = obj.optString("categoryId", "c_other_e"),
                subcategoryName = obj.optString("subcategoryName", ""),
                qty = qty,
                unitPrice = unitPrice
            )
        }
    }
}

data class DerivedTimeframeBudgets(
    val dailySuggested: Long,
    val weeklySuggested: Long,
    val monthlyTotal: Long,
    val threeMonthsSuggested: Long,
    val yearlySuggested: Long
) {
    fun suggestedOverallFor(timeframe: Timeframe): Long = when (timeframe) {
        Timeframe.DAILY -> dailySuggested
        Timeframe.WEEKLY -> weeklySuggested
        Timeframe.MONTHLY -> monthlyTotal
        Timeframe.THREE_MONTHS -> threeMonthsSuggested
        Timeframe.YEARLY -> yearlySuggested
    }
}

/**
 * Single source of truth for the default 13-item monthly budget (Rp 5.875.000) — Work Item [17].
 *
 * Explicit activity -> category / sub-category mapping:
 *  1. KOS                (1  x 2.200.000 = 2.200.000) -> c_ck_33  (Rumah / Kos)     / Kos
 *  2. Makan (Hari Kerja) (23 x    25.000 =   575.000) -> c_food   (Makanan)         / Makan (Hari Kerja)
 *  3. Makan (Hari Libur) (8  x    50.000 =   400.000) -> c_food   (Makanan)         / Makan (Hari Libur)
 *  4. Bensin (Pertamax)  (4  x   100.000 =   400.000) -> c_trans  (Transportasi)    / Bensin
 *  5. Listrik            (1  x   300.000 =   300.000) -> c_bill   (Tagihan)         / Listrik
 *  6. Laundry            (6  x    50.000 =   300.000) -> c_laundry(Laundry)         / Cuci Setrika
 *  7. Paket Data         (1  x   100.000 =   100.000) -> c_ck_37  (Pulsa & Data)    / Paket Data
 *  8. Potong Rambut      (1  x    50.000 =    50.000) -> c_ck_23  (Perawatan)       / Potong Rambut
 *  9. Belanja Bulanan    (1  x   500.000 =   500.000) -> c_shop   (Belanja)         / Belanja Bulanan
 * 10. Genshin            (1  x   100.000 =   100.000) -> c_fun    (Hiburan)         / Genshin
 * 11. HSR                (1  x   100.000 =   100.000) -> c_fun    (Hiburan)         / HSR
 * 12. Galon Air          (2  x    25.000 =    50.000) -> c_shop   (Belanja)         / Galon Air
 * 13. Jajan              (1  x   800.000 =   800.000) -> c_ck_17  (Jajan / Cemilan) / Jajan
 * TOTAL = Rp 5.875.000
 */
object DefaultMonthlyBudget {

    const val DEFAULT_MONTHLY_TOTAL = 5_875_000L

    fun defaultLines(): List<MonthlyBudgetLine> = listOf(
        MonthlyBudgetLine("bl_kos", "KOS", "c_ck_33", "Kos", 1, 2_200_000L),
        MonthlyBudgetLine("bl_makan_kerja", "Makan (Hari Kerja)", "c_food", "Makan (Hari Kerja)", 23, 25_000L),
        MonthlyBudgetLine("bl_makan_libur", "Makan (Hari Libur)", "c_food", "Makan (Hari Libur)", 8, 50_000L),
        MonthlyBudgetLine("bl_bensin", "Bensin (Pertamax)", "c_trans", "Bensin", 4, 100_000L),
        MonthlyBudgetLine("bl_listrik", "Listrik", "c_bill", "Listrik", 1, 300_000L),
        MonthlyBudgetLine("bl_laundry", "Laundry", "c_laundry", "Cuci Setrika", 6, 50_000L),
        MonthlyBudgetLine("bl_paket_data", "Paket Data", "c_ck_37", "Paket Data", 1, 100_000L),
        MonthlyBudgetLine("bl_potong_rambut", "Potong Rambut", "c_ck_23", "Potong Rambut", 1, 50_000L),
        MonthlyBudgetLine("bl_belanja_bulanan", "Belanja Bulanan", "c_shop", "Belanja Bulanan", 1, 500_000L),
        MonthlyBudgetLine("bl_genshin", "Genshin", "c_fun", "Genshin", 1, 100_000L),
        MonthlyBudgetLine("bl_hsr", "HSR", "c_fun", "HSR", 1, 100_000L),
        MonthlyBudgetLine("bl_galon", "Galon Air", "c_shop", "Galon Air", 2, 25_000L),
        MonthlyBudgetLine("bl_jajan", "Jajan", "c_ck_17", "Jajan", 1, 800_000L)
    )

    fun totalOf(lines: List<MonthlyBudgetLine>): Long = lines.sumOf { it.amount }

    fun categoryRollup(lines: List<MonthlyBudgetLine>): Map<String, Long> {
        val map = linkedMapOf<String, Long>()
        for (line in lines) {
            if (line.amount > 0L) {
                map[line.categoryId] = (map[line.categoryId] ?: 0L) + line.amount
            }
        }
        return map
    }

    /**
     * Derives proportional suggested defaults for all timeframes from the monthly total.
     * These are marked as suggestions and can be overridden independently per timeframe.
     */
    fun deriveSuggestions(monthlyTotal: Long): DerivedTimeframeBudgets {
        val m = monthlyTotal.coerceAtLeast(0L)
        return DerivedTimeframeBudgets(
            dailySuggested = (m.toDouble() / 30.0).roundToLong(),
            weeklySuggested = (m.toDouble() / 4.0).roundToLong(),
            monthlyTotal = m,
            threeMonthsSuggested = m * 3L,
            yearlySuggested = m * 12L
        )
    }

    fun defaultLinesJsonArray(): JSONArray = JSONArray().apply {
        defaultLines().forEach { put(it.toJson()) }
    }

    /**
     * Detects whether a legacy/unmodified budget is still using the old v1/v2 placeholder (4,500,000 or 0)
     * so we can safely seed the Rp 5.875.000 default WITHOUT overwriting user-customized budgets.
     */
    fun isUnmodifiedPlaceholderMonthly(overall: Long, customizedFlag: Boolean): Boolean {
        if (customizedFlag) return false
        return overall == 0L || overall == 4_500_000L
    }
}
