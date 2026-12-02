package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class PocketReconcilerTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    @Test
    fun pocketBalance_equalsInitialPlusSumOfAllTransactions() {
        val bni = PocketRecord("p_bni", "Bank BNI", "🏛️", "#EA580C", initialBalance = 1_000_000L)
        val gopay = PocketRecord("p_gopay", "GoPay", "📱", "#0284C7", initialBalance = 50_000L)
        val txs = listOf(
            PocketTxRecord("1", "income", 5_000_000L, "p_bni", null, null, "2026-11-01", "09:00", 1000L),
            PocketTxRecord("2", "expense", 350_000L, "p_bni", null, null, "2026-11-02", "12:00", 2000L),
            PocketTxRecord("3", "transfer", 500_000L, "p_bni", "p_gopay", null, "2026-11-03", "13:00", 3000L),
            PocketTxRecord("4", "investment", 1_000_000L, "p_bni", null, "out", "2026-11-04", "14:00", 4000L),
            PocketTxRecord("5", "adjustment", -150_000L, "p_bni", null, null, "2026-11-05", "15:00", 5000L)
        )

        // BNI: 1,000,000 + 5,000,000 - 350,000 - 500,000 - 1,000,000 - 150,000 = 4,000,000
        assertEquals(4_000_000L, PocketReconciler.computePocketBalance(bni, txs))
        // GoPay: 50,000 + 500,000 = 550,000
        assertEquals(550_000L, PocketReconciler.computePocketBalance(gopay, txs))
        assertEquals(4_550_000L, PocketReconciler.computeTotalActiveBalance(listOf(bni, gopay), txs))
    }

    @Test
    fun editBalance_createsAtomicKoreksiSaldoTransaction_andNoOpsOnZeroDelta() {
        val cash = PocketRecord("p_cash", "Tunai", "💵", "#0B6E4F", initialBalance = 200_000L)
        val txs = listOf(
            PocketTxRecord("1", "expense", 50_000L, "p_cash", null, null, "2026-12-01", "08:00", 1000L)
        )
        // Current balance = 150,000
        val noOp = PocketReconciler.createBalanceCorrection(cash, txs, targetNewBalance = 150_000L, zoneId = jakarta)
        assertTrue(noOp is BalanceCorrectionResult.NoChange)

        // Positive correction: 150,000 -> 225,000 (delta = +75,000)
        val posRes = PocketReconciler.createBalanceCorrection(
            pocket = cash,
            transactions = txs,
            targetNewBalance = 225_000L,
            optionalUserNote = "Uang kembalian",
            nowEpochMs = 1796097600000L,
            zoneId = jakarta
        )
        assertTrue(posRes is BalanceCorrectionResult.Created)
        val created = posRes as BalanceCorrectionResult.Created
        assertEquals(75_000L, created.correctionTransaction.amount)
        assertEquals("adjustment", created.correctionTransaction.type)
        assertEquals(SignTone.POSITIVE, created.preview.signPresentation.tone)
        assertEquals(225_000L, created.reconciledNewBalance)
        assertTrue(created.correctionTransaction.note.contains("Rp 150.000 → Rp 225.000"))

        // Negative correction after previous: 225,000 -> 100,000 (delta = -125,000)
        val negRes = PocketReconciler.createBalanceCorrection(
            pocket = cash,
            transactions = txs + created.correctionTransaction,
            targetNewBalance = 100_000L,
            nowEpochMs = 1796097700000L,
            zoneId = jakarta
        ) as BalanceCorrectionResult.Created
        assertEquals(-125_000L, negRes.correctionTransaction.amount)
        assertEquals(SignTone.NEGATIVE, negRes.preview.signPresentation.tone)
        assertEquals(100_000L, negRes.reconciledNewBalance)
    }

    @Test
    fun deletePolicy_archivesReferencedPocket_andHardDeletesUnusedPocket() {
        val txs = listOf(PocketTxRecord("1", "expense", 10_000L, "p_used", null, null, "2026-12-01", "08:00", 1000L))
        val used = PocketReconciler.decideDeletePolicy("p_used", txs)
        assertEquals(PocketDeletePolicy.ARCHIVE_ONLY, used.policy)
        assertEquals(1, used.referencedTxCount)

        val unused = PocketReconciler.decideDeletePolicy("p_empty", txs)
        assertEquals(PocketDeletePolicy.HARD_DELETE, unused.policy)
        assertEquals(0, unused.referencedTxCount)
    }

    @Test
    fun editBalance_supportsNegativeTargetAndNegativeTotalReconciliation() {
        val cc = PocketRecord("p_cc", "Kartu Kredit", "credit-card", "#4B5563", initialBalance = 100_000L)
        val res = PocketReconciler.createBalanceCorrection(
            pocket = cc,
            transactions = emptyList(),
            targetNewBalance = -250_000L,
            nowEpochMs = 1796098000000L,
            zoneId = jakarta
        ) as BalanceCorrectionResult.Created
        assertEquals(-350_000L, res.correctionTransaction.amount)
        assertEquals(-250_000L, res.reconciledNewBalance)
        assertEquals(-250_000L, PocketReconciler.computeTotalActiveBalance(listOf(cc), listOf(res.correctionTransaction)))
    }
}
