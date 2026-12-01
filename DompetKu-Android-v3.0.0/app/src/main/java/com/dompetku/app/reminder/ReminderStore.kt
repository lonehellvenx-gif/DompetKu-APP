package com.dompetku.app.reminder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class ReminderMode(val wireKey: String) {
    AT_TIME("at_time"),
    COUNTDOWN("countdown");

    companion object {
        fun fromWireKey(key: String?): ReminderMode =
            if (key == "countdown") COUNTDOWN else AT_TIME
    }
}

enum class ReminderRepeat(val wireKey: String) {
    ONCE("once"),
    DAILY("daily"),
    WEEKLY("weekly");

    companion object {
        fun fromWireKey(key: String?): ReminderRepeat = when (key?.lowercase()?.trim()) {
            "daily" -> DAILY
            "weekly" -> WEEKLY
            else -> ONCE
        }
    }
}

data class ReminderItem(
    val id: Int,
    val mode: ReminderMode,
    val repeat: ReminderRepeat,
    val triggerAtEpochMs: Long,
    val label: String,
    val hourOfDay: Int = 20,
    val minute: Int = 0,
    val enabled: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("mode", mode.wireKey)
        put("repeat", repeat.wireKey)
        put("triggerAtEpochMs", triggerAtEpochMs)
        put("label", label)
        put("hourOfDay", hourOfDay)
        put("minute", minute)
        put("enabled", enabled)
    }

    companion object {
        fun fromJson(obj: JSONObject?): ReminderItem? {
            if (obj == null) return null
            val id = obj.optInt("id", -1)
            if (id <= 0) return null
            return ReminderItem(
                id = id,
                mode = ReminderMode.fromWireKey(obj.optString("mode")),
                repeat = ReminderRepeat.fromWireKey(obj.optString("repeat")),
                triggerAtEpochMs = obj.optLong("triggerAtEpochMs", 0L),
                label = obj.optString("label", "Catat transaksi hari ini"),
                hourOfDay = obj.optInt("hourOfDay", 20).coerceIn(0, 23),
                minute = obj.optInt("minute", 0).coerceIn(0, 59),
                enabled = obj.optBoolean("enabled", true)
            )
        }
    }
}

/**
 * Pure, JVM-testable schedule calculator for one-shot, daily, weekly, and countdown reminders.
 */
object ReminderScheduleCalculator {

    fun computeTriggerForDateTime(
        dateIso: String,
        timeHm: String,
        repeat: ReminderRepeat,
        nowEpochMs: Long,
        zoneId: ZoneId
    ): Long {
        val date = LocalDate.parse(dateIso.trim())
        val parts = timeHm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 20
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        var target = LocalDateTime.of(date, LocalTime.of(h, m)).atZone(zoneId)

        // If repeating and target is already in the past, roll forward cleanly to next future occurrence
        if (repeat == ReminderRepeat.DAILY) {
            while (target.toInstant().toEpochMilli() <= nowEpochMs) {
                target = target.plusDays(1)
            }
        } else if (repeat == ReminderRepeat.WEEKLY) {
            while (target.toInstant().toEpochMilli() <= nowEpochMs) {
                target = target.plusWeeks(1)
            }
        }
        return target.toInstant().toEpochMilli()
    }

    fun computeTriggerForCountdown(delayMinutes: Int, nowEpochMs: Long): Long {
        val safeMins = delayMinutes.coerceIn(1, 7 * 24 * 60)
        return nowEpochMs + safeMins.toLong() * 60_000L
    }

    /**
     * Computes the next fire time after an alarm fires (or after device reboot / timezone change).
     * Returns null if a non-repeating reminder has already passed.
     */
    fun computeNextOccurrenceAfter(
        item: ReminderItem,
        nowEpochMs: Long,
        zoneId: ZoneId
    ): Long? {
        if (!item.enabled) return null
        if (item.repeat == ReminderRepeat.ONCE) {
            return if (item.triggerAtEpochMs > nowEpochMs) item.triggerAtEpochMs else null
        }

        // Preserve user's wall-clock hour:minute across DST/timezone changes
        var zdt = Instant.ofEpochMilli(item.triggerAtEpochMs)
            .atZone(zoneId)
            .withHour(item.hourOfDay)
            .withMinute(item.minute)
            .withSecond(0)
            .withNano(0)

        while (zdt.toInstant().toEpochMilli() <= nowEpochMs) {
            zdt = when (item.repeat) {
                ReminderRepeat.DAILY -> zdt.plusDays(1)
                ReminderRepeat.WEEKLY -> zdt.plusWeeks(1)
                ReminderRepeat.ONCE -> return null
            }
        }
        return zdt.toInstant().toEpochMilli()
    }
}

class ReminderStore(context: Context) {
    companion object {
        private const val PREFS_NAME = "dompetku_reminders_prefs"
        private const val KEY_REMINDERS = "reminders_json_v1"
        private const val KEY_NEXT_ID = "next_reminder_id"
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun nextId(): Int {
        val next = prefs.getInt(KEY_NEXT_ID, 100) + 1
        prefs.edit().putInt(KEY_NEXT_ID, next).apply()
        return next
    }

    fun getAll(): List<ReminderItem> {
        val raw = prefs.getString(KEY_REMINDERS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ReminderItem>()
            for (i in 0 until arr.length()) {
                ReminderItem.fromJson(arr.optJSONObject(i))?.let { list.add(it) }
            }
            list.sortedBy { it.triggerAtEpochMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getActive(nowEpochMs: Long = System.currentTimeMillis()): List<ReminderItem> {
        return getAll().filter { it.enabled && (it.repeat != ReminderRepeat.ONCE || it.triggerAtEpochMs > nowEpochMs) }
    }

    fun upsert(item: ReminderItem) {
        val list = getAll().filterNot { it.id == item.id }.toMutableList()
        list.add(item)
        saveAll(list)
    }

    fun remove(id: Int) {
        saveAll(getAll().filterNot { it.id == id })
    }

    fun findById(id: Int): ReminderItem? = getAll().firstOrNull { it.id == id }

    fun saveAll(items: List<ReminderItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_REMINDERS, arr.toString()).apply()
    }

    fun toJsonArray(nowEpochMs: Long = System.currentTimeMillis()): JSONArray = JSONArray().apply {
        getActive(nowEpochMs).forEach { put(it.toJson()) }
    }
}
