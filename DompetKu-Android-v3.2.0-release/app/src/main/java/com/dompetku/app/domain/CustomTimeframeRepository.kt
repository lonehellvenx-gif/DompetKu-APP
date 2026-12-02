package com.dompetku.app.domain

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class SavedCustomTimeframe(
    val id: String,
    val name: String,
    val startIso: String,
    val endIso: String,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val startDate: LocalDate get() = LocalDate.parse(startIso)
    val endDate: LocalDate get() = LocalDate.parse(endIso)
    val spanDays: Long get() = ChronoUnit.DAYS.between(startDate, endDate) + 1L

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("startDate", startIso)
        put("endDate", endIso)
        put("createdAtEpochMs", createdAtEpochMs)
        put("updatedAtEpochMs", updatedAtEpochMs)
    }

    companion object {
        fun fromJson(obj: JSONObject?): SavedCustomTimeframe? {
            if (obj == null) return null
            val startRaw = obj.optString("startDate", "").trim()
            val endRaw = obj.optString("endDate", "").trim()
            val start = try { LocalDate.parse(startRaw) } catch (_: Exception) { return null }
            val end = try { LocalDate.parse(endRaw) } catch (_: Exception) { return null }
            if (start.isAfter(end)) return null
            val rawName = obj.optString("name", "").trim()
            val finalName = rawName.ifEmpty { CustomTimeframeRepository.autoGenerateName(start, end) }
            val id = obj.optString("id", "").trim().ifEmpty { "ctf_${startRaw}_${endRaw}" }
            return SavedCustomTimeframe(
                id = id,
                name = finalName,
                startIso = start.format(DateTimeFormatter.ISO_LOCAL_DATE),
                endIso = end.format(DateTimeFormatter.ISO_LOCAL_DATE),
                createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L),
                updatedAtEpochMs = obj.optLong("updatedAtEpochMs", 0L)
            )
        }
    }
}

sealed class CustomTimeframeOpResult {
    data class Success(val items: List<SavedCustomTimeframe>, val affected: SavedCustomTimeframe?) : CustomTimeframeOpResult()
    data class Error(val code: String, val message: String) : CustomTimeframeOpResult()
}

/**
 * Pure repository & validation engine for saved custom timeframes (T15).
 * Enforces max 10 saved ranges, start <= end validation, and Indonesian auto-name fallback.
 */
object CustomTimeframeRepository {
    const val MAX_SAVED_RANGES = 10

    fun autoGenerateName(startDate: LocalDate, endDate: LocalDate): String {
        val sMon = IndonesianDateFormatter.shortMonth(startDate.monthValue)
        val eMon = IndonesianDateFormatter.shortMonth(endDate.monthValue)
        return when {
            startDate == endDate -> "${startDate.dayOfMonth} $sMon ${startDate.year}"
            startDate.year == endDate.year -> "${startDate.dayOfMonth} $sMon - ${endDate.dayOfMonth} $eMon ${endDate.year}"
            else -> "${startDate.dayOfMonth} $sMon ${startDate.year} - ${endDate.dayOfMonth} $eMon ${endDate.year}"
        }
    }

    fun validateRange(startIso: String, endIso: String): Pair<LocalDate, LocalDate>? {
        val s = try { LocalDate.parse(startIso.trim()) } catch (_: Exception) { return null }
        val e = try { LocalDate.parse(endIso.trim()) } catch (_: Exception) { return null }
        return if (s.isAfter(e)) null else (s to e)
    }

    fun create(
        existing: List<SavedCustomTimeframe>,
        rawName: String?,
        startIso: String,
        endIso: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        idOverride: String? = null
    ): CustomTimeframeOpResult {
        if (existing.size >= MAX_SAVED_RANGES) {
            return CustomTimeframeOpResult.Error("LIMIT_REACHED", "Maksimal $MAX_SAVED_RANGES rentang kustom tersimpan.")
        }
        val valid = validateRange(startIso, endIso)
            ?: return CustomTimeframeOpResult.Error("INVALID_RANGE", "Tanggal mulai harus lebih awal atau sama dengan tanggal akhir.")
        val (s, e) = valid
        val name = rawName?.trim().orEmpty().ifEmpty { autoGenerateName(s, e) }
        val item = SavedCustomTimeframe(
            id = idOverride?.trim()?.takeIf { it.isNotEmpty() } ?: "ctf_$nowEpochMs",
            name = name,
            startIso = s.format(DateTimeFormatter.ISO_LOCAL_DATE),
            endIso = e.format(DateTimeFormatter.ISO_LOCAL_DATE),
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs
        )
        return CustomTimeframeOpResult.Success(existing + item, item)
    }

    fun update(
        existing: List<SavedCustomTimeframe>,
        id: String,
        rawName: String?,
        startIso: String,
        endIso: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): CustomTimeframeOpResult {
        val target = existing.firstOrNull { it.id == id }
            ?: return CustomTimeframeOpResult.Error("NOT_FOUND", "Rentang kustom tidak ditemukan.")
        val valid = validateRange(startIso, endIso)
            ?: return CustomTimeframeOpResult.Error("INVALID_RANGE", "Tanggal mulai harus lebih awal atau sama dengan tanggal akhir.")
        val (s, e) = valid
        val name = rawName?.trim().orEmpty().ifEmpty { autoGenerateName(s, e) }
        val updated = target.copy(
            name = name,
            startIso = s.format(DateTimeFormatter.ISO_LOCAL_DATE),
            endIso = e.format(DateTimeFormatter.ISO_LOCAL_DATE),
            updatedAtEpochMs = nowEpochMs
        )
        val next = existing.map { if (it.id == id) updated else it }
        return CustomTimeframeOpResult.Success(next, updated)
    }

    fun rename(
        existing: List<SavedCustomTimeframe>,
        id: String,
        rawName: String?,
        nowEpochMs: Long = System.currentTimeMillis()
    ): CustomTimeframeOpResult {
        val target = existing.firstOrNull { it.id == id }
            ?: return CustomTimeframeOpResult.Error("NOT_FOUND", "Rentang kustom tidak ditemukan.")
        return update(existing, id, rawName, target.startIso, target.endIso, nowEpochMs)
    }

    fun delete(existing: List<SavedCustomTimeframe>, id: String): CustomTimeframeOpResult {
        val removed = existing.firstOrNull { it.id == id }
            ?: return CustomTimeframeOpResult.Error("NOT_FOUND", "Rentang kustom tidak ditemukan.")
        return CustomTimeframeOpResult.Success(existing.filterNot { it.id == id }, removed)
    }

    fun parseJsonArray(arr: JSONArray?): List<SavedCustomTimeframe> {
        if (arr == null) return emptyList()
        val seenIds = mutableSetOf<String>()
        val out = mutableListOf<SavedCustomTimeframe>()
        for (i in 0 until arr.length()) {
            if (out.size >= MAX_SAVED_RANGES) break
            val item = SavedCustomTimeframe.fromJson(arr.optJSONObject(i)) ?: continue
            if (seenIds.add(item.id)) out.add(item)
        }
        return out
    }

    fun toJsonArray(items: List<SavedCustomTimeframe>): JSONArray = JSONArray().apply {
        items.take(MAX_SAVED_RANGES).forEach { put(it.toJson()) }
    }

    fun toRangeJson(item: SavedCustomTimeframe, zoneId: ZoneId = ZoneId.systemDefault()): JSONObject {
        val s = item.startDate
        val e = item.endDate
        val startEpoch = s.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endEpochExcl = e.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val prevEnd = s.minusDays(1)
        val prevStart = prevEnd.minusDays((item.spanDays - 1L).coerceAtLeast(0L))
        return JSONObject().apply {
            put("current", JSONObject().apply {
                put("timeframe", "custom")
                put("customId", item.id)
                put("startDate", item.startIso)
                put("endDate", item.endIso)
                put("startEpochMs", startEpoch)
                put("endEpochMsExclusive", endEpochExcl)
                put("label", item.name)
                put("stepOffset", 0)
                put("isCurrentPeriod", true)
            })
            put("previous", JSONObject().apply {
                put("timeframe", "custom")
                put("startDate", prevStart.format(DateTimeFormatter.ISO_LOCAL_DATE))
                put("endDate", prevEnd.format(DateTimeFormatter.ISO_LOCAL_DATE))
                put("startEpochMs", prevStart.atStartOfDay(zoneId).toInstant().toEpochMilli())
                put("endEpochMsExclusive", prevEnd.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli())
                put("label", autoGenerateName(prevStart, prevEnd))
                put("stepOffset", -1)
                put("isCurrentPeriod", false)
            })
        }
    }
}
