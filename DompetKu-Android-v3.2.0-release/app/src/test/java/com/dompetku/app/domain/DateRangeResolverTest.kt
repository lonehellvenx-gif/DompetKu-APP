package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DateRangeResolverTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    private fun resolverAt(isoDateTime: String, zone: ZoneId = jakarta): DateRangeResolver {
        val instant = ZonedDateTime.parse(isoDateTime).toInstant()
        val clock = Clock.fixed(instant, zone)
        return DateRangeResolver(clock = clock, zoneIdProvider = { zone })
    }

    @Test
    fun daily_isSingleDate_inAsiaJakarta_evenAfterMidnight() {
        val resolver = resolverAt("2026-12-01T00:15:00+07:00")
        val range = resolver.resolve(Timeframe.DAILY)

        assertEquals(LocalDate.of(2026, 12, 1), range.startDate)
        assertEquals(LocalDate.of(2026, 12, 1), range.endDate)
        assertEquals("01 Des 2026", range.label)
        assertTrue(range.isCurrentPeriod)
        assertEquals(
            LocalDate.of(2026, 12, 1).atStartOfDay(jakarta).toInstant().toEpochMilli(),
            range.startEpochMs
        )
        assertEquals(
            LocalDate.of(2026, 12, 2).atStartOfDay(jakarta).toInstant().toEpochMilli(),
            range.endEpochMsExclusive
        )
    }

    @Test
    fun weekly_calendarMonthAnchoredBuckets_boundaries_7to8_14to15_21to22() {
        val r7 = resolverAt("2026-10-07T12:00:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 10, 1), r7.startDate)
        assertEquals(LocalDate.of(2026, 10, 7), r7.endDate)

        val r8 = resolverAt("2026-10-08T00:01:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 10, 8), r8.startDate)
        assertEquals(LocalDate.of(2026, 10, 14), r8.endDate)

        val r14 = resolverAt("2026-10-14T23:59:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 10, 8), r14.startDate)
        assertEquals(LocalDate.of(2026, 10, 14), r14.endDate)

        val r15 = resolverAt("2026-10-15T00:01:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 10, 15), r15.startDate)
        assertEquals(LocalDate.of(2026, 10, 21), r15.endDate)

        val r21 = resolverAt("2026-10-21T23:59:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 10, 15), r21.startDate)
        assertEquals(LocalDate.of(2026, 10, 21), r21.endDate)

        val r22 = resolverAt("2026-10-22T00:01:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 10, 22), r22.startDate)
        assertEquals(LocalDate.of(2026, 10, 31), r22.endDate)
    }

    @Test
    fun weekly_lastBucketHandles_28_29_30_31_monthEnds_andResetsOnDay1() {
        val feb2026 = resolverAt("2026-02-25T10:00:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 2, 22), feb2026.startDate)
        assertEquals(LocalDate.of(2026, 2, 28), feb2026.endDate)

        val feb2028 = resolverAt("2028-02-29T10:00:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2028, 2, 22), feb2028.startDate)
        assertEquals(LocalDate.of(2028, 2, 29), feb2028.endDate)

        val nov2026 = resolverAt("2026-11-30T10:00:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 11, 22), nov2026.startDate)
        assertEquals(LocalDate.of(2026, 11, 30), nov2026.endDate)

        val dec1 = resolverAt("2026-12-01T00:01:00+07:00").resolve(Timeframe.WEEKLY)
        assertEquals(LocalDate.of(2026, 12, 1), dec1.startDate)
        assertEquals(LocalDate.of(2026, 12, 7), dec1.endDate)

        val prevFromJan = resolverAt("2027-01-03T10:00:00+07:00").resolve(Timeframe.WEEKLY, stepOffset = -1)
        assertEquals(LocalDate.of(2026, 12, 22), prevFromJan.startDate)
        assertEquals(LocalDate.of(2026, 12, 31), prevFromJan.endDate)
        assertFalse(prevFromJan.isCurrentPeriod)
    }

    @Test
    fun monthly_handlesAllMonthLengthsAndLeapYears() {
        val febNonLeap = resolverAt("2026-02-15T10:00:00+07:00").resolve(Timeframe.MONTHLY)
        assertEquals(LocalDate.of(2026, 2, 1), febNonLeap.startDate)
        assertEquals(LocalDate.of(2026, 2, 28), febNonLeap.endDate)

        val febLeap = resolverAt("2024-02-10T10:00:00+07:00").resolve(Timeframe.MONTHLY)
        assertEquals(LocalDate.of(2024, 2, 1), febLeap.startDate)
        assertEquals(LocalDate.of(2024, 2, 29), febLeap.endDate)

        val apr = resolverAt("2026-04-30T23:59:00+07:00").resolve(Timeframe.MONTHLY)
        assertEquals(LocalDate.of(2026, 4, 1), apr.startDate)
        assertEquals(LocalDate.of(2026, 4, 30), apr.endDate)

        val oct = resolverAt("2026-10-01T00:00:00+07:00").resolve(Timeframe.MONTHLY)
        assertEquals(LocalDate.of(2026, 10, 1), oct.startDate)
        assertEquals(LocalDate.of(2026, 10, 31), oct.endDate)
    }

    @Test
    fun threeMonths_spansYearBoundaryCorrectly() {
        val jan = resolverAt("2026-01-15T10:00:00+07:00").resolve(Timeframe.THREE_MONTHS)
        assertEquals(LocalDate.of(2025, 11, 1), jan.startDate)
        assertEquals(LocalDate.of(2026, 1, 31), jan.endDate)

        val febLeap = resolverAt("2028-02-10T10:00:00+07:00").resolve(Timeframe.THREE_MONTHS)
        assertEquals(LocalDate.of(2027, 12, 1), febLeap.startDate)
        assertEquals(LocalDate.of(2028, 2, 29), febLeap.endDate)
    }

    @Test
    fun yearly_handlesDecToJanRollover() {
        val dec31 = resolverAt("2026-12-31T23:59:59+07:00").resolve(Timeframe.YEARLY)
        assertEquals(LocalDate.of(2026, 1, 1), dec31.startDate)
        assertEquals(LocalDate.of(2026, 12, 31), dec31.endDate)

        val jan1 = resolverAt("2027-01-01T00:00:01+07:00").resolve(Timeframe.YEARLY)
        assertEquals(LocalDate.of(2027, 1, 1), jan1.startDate)
        assertEquals(LocalDate.of(2027, 12, 31), jan1.endDate)
        assertEquals("Tahun 2027", jan1.label)
    }
}
