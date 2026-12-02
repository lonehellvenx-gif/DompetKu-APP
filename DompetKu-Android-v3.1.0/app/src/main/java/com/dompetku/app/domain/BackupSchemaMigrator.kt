package com.dompetku.app.domain

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

sealed class MigrationResult {
    data class Success(
        val migratedPayloadJson: String,
        val transactionCount: Int,
        val sourceSchemaVersion: Int,
        val exportedAtEpochMs: Long?,
        val extractedLegacyPin: String? = null
    ) : MigrationResult()

    data class Error(
        val code: MigrationErrorCode,
        val detail: String,
        val detectedVersion: Int? = null
    ) : MigrationResult()
}

enum class MigrationErrorCode {
    CORRUPT_JSON,
    CHECKSUM_MISMATCH,
    NEWER_SCHEMA,
    MISSING_REQUIRED_FIELDS
}

/**
 * Non-destructive schema migrator (v1 -> v2 -> v3) with SHA-256 backup envelope verification.
 *
 * Schema v3 guarantees:
 * 1. Plaintext settings.pin is NEVER retained in JSON or exported backups; any legacy 4-digit PIN
 *    is surfaced via [MigrationResult.Success.extractedLegacyPin] so PinSecurityManager can stage
 *    it as a Keystore-protected PBKDF2 hash for one-time verification.
 * 2. Pockets receive sortOrder defaults without altering balances.
 * 3. Default 13-item monthly budget (Rp 5.875.000) is seeded ONLY on fresh install or unmodified
 *    placeholder budgets — NEVER overwriting a user-customized monthly budget.
 */
object BackupSchemaMigrator {

    const val CURRENT_SCHEMA_VERSION = 4

    private val DEFAULT_SUBCATEGORIES: Map<String, List<String>> = mapOf(
        "c_food" to listOf("Makan (Hari Kerja)", "Makan (Hari Libur)", "Makan Siang", "Makan Malam", "Sarapan", "Masak di Rumah"),
        "c_ck_17" to listOf("Jajan", "Kopi", "Snack", "Minuman"),
        "c_trans" to listOf("Bensin", "GoRide", "GoCar", "Parkir", "Tiket KAI", "Cuci Motor"),
        "c_shop" to listOf("Belanja Bulanan", "Galon Air", "Kebutuhan Harian", "Perabot"),
        "c_bill" to listOf("Listrik", "Internet / WiFi", "Air"),
        "c_fun" to listOf("Genshin", "HSR", "Top Up Game", "Streaming", "Nonton"),
        "c_ck_33" to listOf("Kos", "Perawatan Rumah"),
        "c_laundry" to listOf("Cuci Setrika", "Cuci Kilat"),
        "c_health" to listOf("BPJS", "Apotek / Obat", "Dokter"),
        "c_ck_37" to listOf("Paket Data", "Pulsa"),
        "c_ck_23" to listOf("Potong Rambut", "Perawatan"),
        "c_salary" to listOf("Gaji Bulanan", "Tunjangan"),
        "c_bonus" to listOf("Konsinyering", "Beras", "Insentif"),
        "c_transfer_in" to listOf("Keluarga", "Reimburse", "Transfer")
    )

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun wrapWithEnvelope(
        payloadJson: String,
        appVersion: String = "3.1.0",
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val payloadObj = JSONObject(payloadJson)
        // Security guardrail [2]: never export plaintext PIN in any backup file
        payloadObj.optJSONObject("settings")?.remove("pin")
        payloadObj.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        val canonicalPayload = payloadObj.toString()
        val envelope = JSONObject().apply {
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("appVersion", appVersion)
            put("exportedAtEpochMs", exportedAtEpochMs)
            put("checksumSha256", sha256Hex(canonicalPayload))
            put("payload", payloadObj)
        }
        return envelope.toString(2)
    }

    fun validateAndMigrate(
        rawJson: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MigrationResult {
        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            return MigrationResult.Error(MigrationErrorCode.CORRUPT_JSON, e.message ?: "Invalid JSON")
        }

        val exportedAt = if (root.has("exportedAtEpochMs") && !root.isNull("exportedAtEpochMs")) {
            root.optLong("exportedAtEpochMs", 0L).takeIf { it > 0L }
        } else null

        val sourceVersion = root.optInt("schemaVersion", 1)
        if (sourceVersion > CURRENT_SCHEMA_VERSION) {
            return MigrationResult.Error(
                code = MigrationErrorCode.NEWER_SCHEMA,
                detail = "Unsupported schema version $sourceVersion",
                detectedVersion = sourceVersion
            )
        }

        val payload: JSONObject = if (root.has("payload") && root.optJSONObject("payload") != null) {
            val inner = root.getJSONObject("payload")
            val expectedHash = root.optString("checksumSha256", "")
            if (expectedHash.isNotBlank()) {
                val actualHash = sha256Hex(inner.toString())
                if (!expectedHash.equals(actualHash, ignoreCase = true)) {
                    return MigrationResult.Error(MigrationErrorCode.CHECKSUM_MISMATCH, "SHA-256 mismatch")
                }
            }
            inner
        } else {
            root
        }

        val pockets = payload.optJSONArray("pockets")
        val transactions = payload.optJSONArray("transactions")
        if (pockets == null || transactions == null) {
            return MigrationResult.Error(
                code = MigrationErrorCode.MISSING_REQUIRED_FIELDS,
                detail = "Missing pockets or transactions array"
            )
        }

        val (migrated, legacyPin) = migratePayloadToV4(payload, zoneId)
        return MigrationResult.Success(
            migratedPayloadJson = migrated.toString(),
            transactionCount = migrated.getJSONArray("transactions").length(),
            sourceSchemaVersion = sourceVersion,
            exportedAtEpochMs = exportedAt,
            extractedLegacyPin = legacyPin
        )
    }

    fun migratePayloadToV3(
        payload: JSONObject,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<JSONObject, String?> = migratePayloadToV4(payload, zoneId)

    /**
     * Non-destructive migration chain v1 -> v2 -> v3 -> v4 (T11):
     * - Preserves negative pocket initialBalances and negative adjustment amounts without clamping.
     * - Preserves stored category & pocket icon IDs (legacy emojis or Lucide keys).
     * - Adds & validates customTimeframes (max 10, start <= end, auto-name fallback).
     * - Adds UI pref defaults in settings (hideBalance = true, lastTimeframe = "daily", lastCustomTimeframeId = "").
     * - Keeps all stored budget data intact across all timeframes (T8).
     */
    fun migratePayloadToV4(
        payload: JSONObject,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<JSONObject, String?> {
        val out = JSONObject(payload.toString())
        out.put("schemaVersion", CURRENT_SCHEMA_VERSION)

        // 1. Pockets sortOrder
        val pockets = out.optJSONArray("pockets") ?: JSONArray()
        for (i in 0 until pockets.length()) {
            val p = pockets.optJSONObject(i) ?: continue
            if (!p.has("sortOrder")) p.put("sortOrder", i)
            if (!p.has("archived")) p.put("archived", false)
        }
        out.put("pockets", pockets)

        // 2. Transactions: backfill timestampEpochMs
        val txs = out.optJSONArray("transactions") ?: JSONArray()
        val observedSubcats = mutableMapOf<String, LinkedHashSet<String>>()
        for (i in 0 until txs.length()) {
            val tx = txs.optJSONObject(i) ?: continue
            if (!tx.has("timestampEpochMs") || tx.optLong("timestampEpochMs", 0L) <= 0L) {
                val dateStr = tx.optString("date", "")
                val timeStr = tx.optString("time", "12:00").ifBlank { "12:00" }
                tx.put("timestampEpochMs", parseDateTimeToEpochMs(dateStr, timeStr, zoneId))
            }
            if (!tx.has("subcat")) tx.put("subcat", "")
            if (!tx.has("tags")) tx.put("tags", JSONArray())
            val cid = tx.optString("categoryId", "")
            val sub = tx.optString("subcat", "").trim()
            if (cid.isNotBlank() && sub.isNotBlank()) {
                observedSubcats.getOrPut(cid) { LinkedHashSet() }.add(sub)
            }
        }

        // 3. Categories: ensure Potong Rambut / Perawatan (c_ck_23) exists for default budget mapping + seed subcategories
        val cats = out.optJSONArray("categories") ?: JSONArray()
        val catIds = mutableSetOf<String>()
        for (i in 0 until cats.length()) {
            val cat = cats.optJSONObject(i) ?: continue
            catIds.add(cat.optString("id", ""))
        }
        if ("c_ck_23" !in catIds) {
            cats.put(JSONObject().apply {
                put("id", "c_ck_23")
                put("name", "Perawatan")
                put("type", "expense")
                put("icon", "💈")
                put("color", "#DB2777")
                put("sortOrder", cats.length())
                put("archived", false)
                put("subcategories", JSONArray())
            })
        }

        val seededFlag = out.optBoolean("subcategoriesSeeded", false)
        for (i in 0 until cats.length()) {
            val cat = cats.optJSONObject(i) ?: continue
            val cid = cat.optString("id", "c_$i")
            if (!cat.has("sortOrder")) cat.put("sortOrder", i)
            if (!cat.has("archived")) cat.put("archived", false)

            val subArr = cat.optJSONArray("subcategories") ?: JSONArray()
            val existingNames = mutableSetOf<String>()
            for (j in 0 until subArr.length()) {
                val subObj = subArr.optJSONObject(j) ?: continue
                existingNames.add(subObj.optString("name", "").trim().lowercase())
                if (!subObj.has("archived")) subObj.put("archived", false)
            }

            if (!seededFlag || subArr.length() == 0) {
                DEFAULT_SUBCATEGORIES[cid].orEmpty().forEachIndexed { idx, name ->
                    if (existingNames.add(name.lowercase())) {
                        subArr.put(JSONObject().apply {
                            put("id", "sub_${cid}_$idx")
                            put("name", name)
                            put("archived", false)
                        })
                    }
                }
            }
            observedSubcats[cid]?.forEachIndexed { idx, name ->
                if (existingNames.add(name.lowercase())) {
                    subArr.put(JSONObject().apply {
                        put("id", "sub_${cid}_obs_$idx")
                        put("name", name)
                        put("archived", false)
                    })
                }
            }
            cat.put("subcategories", subArr)
        }
        out.put("categories", cats)
        out.put("subcategoriesSeeded", true)

        // 4. Budgets v2 -> v3: preserve customized user budgets; seed Rp 5.875.000 13-item monthly budget only if uncustomized
        val budgetsObj = out.optJSONObject("budgets") ?: JSONObject()
        val byTf = if (budgetsObj.has("byTimeframe")) {
            budgetsObj.getJSONObject("byTimeframe")
        } else {
            val legacyOverall = budgetsObj.optLong("overall", 0L)
            val legacyByCat = budgetsObj.optJSONObject("byCategory") ?: JSONObject()
            JSONObject().apply {
                put("daily", JSONObject().apply { put("overall", 0L); put("byCategory", JSONObject()) })
                put("weekly", JSONObject().apply { put("overall", 0L); put("byCategory", JSONObject()) })
                put("monthly", JSONObject().apply {
                    put("overall", legacyOverall)
                    put("byCategory", JSONObject(legacyByCat.toString()))
                })
                put("three_months", JSONObject().apply { put("overall", 0L); put("byCategory", JSONObject()) })
                put("yearly", JSONObject().apply { put("overall", 0L); put("byCategory", JSONObject()) })
            }
        }

        val monthlyObj = byTf.optJSONObject("monthly") ?: JSONObject().apply {
            put("overall", 0L)
            put("byCategory", JSONObject())
        }
        val monthlyOverall = monthlyObj.optLong("overall", 0L)
        val alreadyCustomized = budgetsObj.optBoolean("monthlyCustomized", false)
        val hasLines = budgetsObj.optJSONArray("monthlyLines")?.let { it.length() > 0 } ?: false

        if (!hasLines && DefaultMonthlyBudget.isUnmodifiedPlaceholderMonthly(monthlyOverall, alreadyCustomized)) {
            val defaultLines = DefaultMonthlyBudget.defaultLines()
            val rollup = DefaultMonthlyBudget.categoryRollup(defaultLines)
            val catRollupJson = JSONObject()
            rollup.forEach { (k, v) -> catRollupJson.put(k, v) }
            monthlyObj.put("overall", DefaultMonthlyBudget.DEFAULT_MONTHLY_TOTAL)
            monthlyObj.put("byCategory", catRollupJson)
            byTf.put("monthly", monthlyObj)
            budgetsObj.put("monthlyLines", DefaultMonthlyBudget.defaultLinesJsonArray())
            budgetsObj.put("monthlyCustomized", false)
        } else {
            if (!budgetsObj.has("monthlyLines")) {
                budgetsObj.put("monthlyLines", JSONArray())
            }
            if (!budgetsObj.has("monthlyCustomized")) {
                budgetsObj.put("monthlyCustomized", monthlyOverall > 0L && monthlyOverall != DefaultMonthlyBudget.DEFAULT_MONTHLY_TOTAL)
            }
        }

        listOf("daily", "weekly", "monthly", "three_months", "yearly").forEach { tf ->
            if (!byTf.has(tf)) {
                byTf.put(tf, JSONObject().apply { put("overall", 0L); put("byCategory", JSONObject()) })
            }
        }
        budgetsObj.put("byTimeframe", byTf)
        out.put("budgets", budgetsObj)

        // 5. Extract & strip legacy plaintext PIN from settings (Work Item [2])
        val settings = out.optJSONObject("settings") ?: JSONObject().apply {
            put("dark", false)
            put("currency", "IDR")
            put("reminderTime", "20:00")
        }
        val legacyPin = settings.optString("pin", "").trim().takeIf { it.isNotEmpty() }
        settings.remove("pin")
        if (!settings.has("hideBalance")) settings.put("hideBalance", true)
        val validTimeframes = setOf("daily", "weekly", "monthly", "three_months", "yearly", "custom")
        val rawTf = settings.optString("lastTimeframe", "daily").trim().lowercase()
        settings.put("lastTimeframe", if (rawTf in validTimeframes) rawTf else "daily")
        if (!settings.has("lastCustomTimeframeId") || settings.isNull("lastCustomTimeframeId")) {
            settings.put("lastCustomTimeframeId", "")
        }
        out.put("settings", settings)

        // 6. v3 -> v4: Saved Custom Timeframes (T15 + T11)
        val parsedCustomTfs = CustomTimeframeRepository.parseJsonArray(out.optJSONArray("customTimeframes"))
        out.put("customTimeframes", CustomTimeframeRepository.toJsonArray(parsedCustomTfs))
        if (settings.optString("lastTimeframe") == "custom") {
            val activeCustomId = settings.optString("lastCustomTimeframeId", "")
            if (activeCustomId.isNotBlank() && parsedCustomTfs.none { it.id == activeCustomId }) {
                settings.put("lastCustomTimeframeId", parsedCustomTfs.firstOrNull()?.id ?: "")
            }
        }

        if (!out.has("smartDefaults")) {
            out.put("smartDefaults", JSONObject().apply { put("lastSubcategoryByCategory", JSONObject()) })
        }
        if (!out.has("backupMeta")) {
            out.put("backupMeta", JSONObject().apply {
                put("lastDriveBackupAt", 0L)
                put("lastLocalBackupAt", 0L)
            })
        }
        if (!out.has("recurring")) out.put("recurring", JSONArray())
        if (!out.has("debts")) out.put("debts", JSONArray())

        return out to legacyPin
    }

    private fun parseDateTimeToEpochMs(dateStr: String, timeStr: String, zoneId: ZoneId): Long {
        return try {
            val date = LocalDate.parse(dateStr.trim())
            val parts = timeStr.trim().split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 12
            val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(zoneId).toInstant().toEpochMilli()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }
}
