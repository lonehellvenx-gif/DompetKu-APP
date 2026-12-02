package com.dompetku.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    @Test
    fun countdownComputesExactFutureEpochMs() {
        val now = ZonedDateTime.parse("2026-12-01T12:00:00+07:00").toInstant().toEpochMilli()
        val trigger = ReminderScheduleCalculator.computeTriggerForCountdown(delayMinutes = 30, nowEpochMs = now)
        assertEquals(now + 30 * 60_000L, trigger)
    }

    @Test
    fun dailyRepeatRollsForwardIfRequestedTimeAlreadyPassedToday() {
        val now = ZonedDateTime.parse("2026-12-01T21:00:00+07:00").toInstant().toEpochMilli()
        val trigger = ReminderScheduleCalculator.computeTriggerForDateTime(
            dateIso = "2026-12-01",
            timeHm = "20:00",
            repeat = ReminderRepeat.DAILY,
            nowEpochMs = now,
            zoneId = jakarta
        )
        val zdt = Instant.ofEpochMilli(trigger).atZone(jakarta)
        assertEquals(2026, zdt.year)
        assertEquals(12, zdt.monthValue)
        assertEquals(2, zdt.dayOfMonth)
        assertEquals(20, zdt.hour)
        assertEquals(0, zdt.minute)
    }

    @Test
    fun rebootReschedule_dropsExpiredOnceReminder_andAdvancesWeeklyReminder() {
        val now = ZonedDateTime.parse("2026-12-05T10:00:00+07:00").toInstant().toEpochMilli()
        val pastOnce = ReminderItem(
            id = 1,
            mode = ReminderMode.COUNTDOWN,
            repeat = ReminderRepeat.ONCE,
            triggerAtEpochMs = ZonedDateTime.parse("2026-12-01T15:00:00+07:00").toInstant().toEpochMilli(),
            label = "Cek pengeluaran"
        )
        assertNull(ReminderScheduleCalculator.computeNextOccurrenceAfter(pastOnce, now, jakarta))

        val weekly = ReminderItem(
            id = 2,
            mode = ReminderMode.AT_TIME,
            repeat = ReminderRepeat.WEEKLY,
            triggerAtEpochMs = ZonedDateTime.parse("2026-12-01T20:00:00+07:00").toInstant().toEpochMilli(),
            label = "Rekap mingguan",
            hourOfDay = 20,
            minute = 0
        )
        val nextWeekly = ReminderScheduleCalculator.computeNextOccurrenceAfter(weekly, now, jakarta)
        assertNotNull(nextWeekly)
        val zdt = Instant.ofEpochMilli(nextWeekly!!).atZone(jakarta)
        assertEquals(2026, zdt.year)
        assertEquals(12, zdt.monthValue)
        assertEquals(8, zdt.dayOfMonth) // Dec 1 + 7 days
        assertEquals(20, zdt.hour)
        assertTrue(nextWeekly > now)
    }
}
