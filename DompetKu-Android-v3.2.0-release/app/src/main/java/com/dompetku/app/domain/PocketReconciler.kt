package com.dompetku.app.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class PocketRecord(
    val id: String,
    val name: String,
    val icon: String,
    val color: String,
    val initialBalance: Long,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val shared: Boolean = false
)

data class PocketTxRecord(
    val id: String,
    val type: String,
    val amount: Long,
    val pocketId: String,
    val toPocketId: String? = null,
    val invDir: String? = null,
    val dateIso: String,
    val timeHm: String,
    val timestampEpochMs: Long,
    val note: String = ""
)

data class BalanceCorrectionPreview(
    val pocketId: String,
    val pocketName: String,
    val oldBalance: Long,
    val newBalance: Long,
    val delta: Long,
    val signPresentation: SignPresentation,
    val autoNote: String
)

sealed class BalanceCorrectionResult {
    object NoChange : BalanceCorrectionResult()
    data class Created(
        val correctionTransaction: PocketTxRecord,
        val preview: BalanceCorrectionPreview,
        val reconciledNewBalance: Long
    ) : BalanceCorrectionResult()
}

enum class PocketDeletePolicy {
    ARCHIVE_ONLY,
    HARD_DELETE
}

data class PocketDeleteDecision(
    val policy: PocketDeletePolicy,
    val referencedTxCount: Int
)

/**
 * Pure single-source-of-truth pocket balance calculator and atomic balance-correction generator (Work Item [6]).
 *
 * Invariant:
 *   balance(pocket) == pocket.initialBalance + sum(effect of every transaction touching pocket)
 *
 * Editing a pocket's balance NEVER silently overwrites initialBalance; it emits a single
 * "adjustment" (Koreksi Saldo) transaction with delta = newBalance - currentBalance so
 * the pocket balance, transaction ledger, and audit trail remain 100% reconciled.
 */
object PocketReconciler {

    fun computePocketBalance(pocket: PocketRecord, transactions: List<PocketTxRecord>): Long {
        var balance = pocket.initialBalance
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.INCOME.wireKey -> {
                    if (tx.pocketId == pocket.id) balance += tx.amount
                }
                TransactionType.EXPENSE.wireKey -> {
                    if (tx.pocketId == pocket.id) balance -= tx.amount
                }
                TransactionType.TRANSFER.wireKey -> {
                    if (tx.pocketId == pocket.id) balance -= tx.amount
                    if (tx.toPocketId == pocket.id) balance += tx.amount
                }
                TransactionType.ADJUSTMENT.wireKey -> {
                    if (tx.pocketId == pocket.id) balance += tx.amount
                }
                TransactionType.INVESTMENT.wireKey -> {
                    if (tx.pocketId == pocket.id) {
                        balance += if (tx.invDir == "in") tx.amount else -tx.amount
                    }
                }
            }
        }
        return balance
    }

    fun computeTotalActiveBalance(pockets: List<PocketRecord>, transactions: List<PocketTxRecord>): Long {
        return pockets.filter { !it.archived }.sumOf { computePocketBalance(it, transactions) }
    }

    fun previewBalanceCorrection(
        pocket: PocketRecord,
        transactions: List<PocketTxRecord>,
        targetNewBalance: Long,
        optionalUserNote: String = ""
    ): BalanceCorrectionPreview {
        val currentBal = computePocketBalance(pocket, transactions)
        val delta = targetNewBalance - currentBal
        val baseNote = "Koreksi saldo: ${CurrencyFormatter.formatIdr(currentBal)} → ${CurrencyFormatter.formatIdr(targetNewBalance)}"
        val fullNote = if (optionalUserNote.isNotBlank()) "$baseNote (${optionalUserNote.trim()})" else baseNote
        return BalanceCorrectionPreview(
            pocketId = pocket.id,
            pocketName = pocket.name,
            oldBalance = currentBal,
            newBalance = targetNewBalance,
            delta = delta,
            signPresentation = SignColorResolver.signColor(delta),
            autoNote = fullNote
        )
    }

    /**
     * Generates a Koreksi Saldo transaction if delta != 0 and verifies the resulting balance matches [targetNewBalance].
     */
    fun createBalanceCorrection(
        pocket: PocketRecord,
        transactions: List<PocketTxRecord>,
        targetNewBalance: Long,
        optionalUserNote: String = "",
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        txId: String = "tx_adj_$nowEpochMs"
    ): BalanceCorrectionResult {
        val preview = previewBalanceCorrection(pocket, transactions, targetNewBalance, optionalUserNote)
        if (preview.delta == 0L) return BalanceCorrectionResult.NoChange

        val zdt = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val dateIso = zdt.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val timeHm = zdt.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))

        val correctionTx = PocketTxRecord(
            id = txId,
            type = TransactionType.ADJUSTMENT.wireKey,
            amount = preview.delta,
            pocketId = pocket.id,
            toPocketId = null,
            invDir = null,
            dateIso = dateIso,
            timeHm = timeHm,
            timestampEpochMs = nowEpochMs,
            note = preview.autoNote
        )

        val reconciled = computePocketBalance(pocket, transactions + correctionTx)
        check(reconciled == targetNewBalance) {
            "Balance reconciliation invariant failed: expected=$targetNewBalance actual=$reconciled"
        }

        return BalanceCorrectionResult.Created(
            correctionTransaction = correctionTx,
            preview = preview,
            reconciledNewBalance = reconciled
        )
    }

    /**
     * Deletion policy for pockets:
     * - Referenced by >= 1 transaction -> ARCHIVE_ONLY (soft delete preserves history & reconciliation)
     * - Referenced by 0 transactions -> HARD_DELETE allowed after user confirmation
     */
    fun decideDeletePolicy(pocketId: String, transactions: List<PocketTxRecord>): PocketDeleteDecision {
        val count = transactions.count { it.pocketId == pocketId || it.toPocketId == pocketId }
        val policy = if (count > 0) PocketDeletePolicy.ARCHIVE_ONLY else PocketDeletePolicy.HARD_DELETE
        return PocketDeleteDecision(policy = policy, referencedTxCount = count)
    }
}
