package com.dompetku.app.domain

import org.json.JSONObject
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class Timeframe(val wireKey: String) {
    DAILY("daily"),
    WEEKLY("weekly"),
    MONTHLY("monthly"),
    THREE_MONTHS("three_months"),
    YEARLY("yearly");

    companion object {
        fun fromWireKey(key: String?): Timeframe {
            return when (key?.lowercase()?.trim()) {
                "daily" -> DAILY
                "weekly" -> WEEKLY
                "monthly" -> MONTHLY
                "three_months", "quarterly" -> THREE_MONTHS
                "yearly" -> YEARLY
                else -> DAILY
            }
        }
    }
}

data class ResolvedDateRange(
    val timeframe: Timeframe,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val startEpochMs: Long,
    val endEpochMsExclusive: Long,
    val label: String,
    val stepOffset: Int,
    val isCurrentPeriod: Boolean
) {
    val startIso: String get() = startDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
    val endIso: String get() = endDate.format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun contains(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)

    fun containsEpochMs(epochMs: Long): Boolean = epochMs >= startEpochMs && epochMs < endEpochMsExclusive

    fun toJson(): JSONObject = JSONObject().apply {
        put("timeframe", timeframe.wireKey)
        put("startDate", startIso)
        put("endDate", endIso)
        put("startEpochMs", startEpochMs)
        put("endEpochMsExclusive", endEpochMsExclusive)
        put("label", label)
        put("stepOffset", stepOffset)
        put("isCurrentPeriod", isCurrentPeriod)
    }
}

class DateRangeResolver(
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zoneIdProvider: () -> ZoneId = { clock.zone }
) {
    companion object {
        private val MONTH_SHORT_ID = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
            "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
        )
        private val MONTH_FULL_ID = arrayOf(
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember"
        )

        fun formatDayMonthYear(date: LocalDate): String {
            val dd = date.dayOfMonth.toString().padStart(2, '0')
            val mon = MONTH_SHORT_ID[date.monthValue - 1]
            return "$dd $mon ${date.year}"
        }

        fun formatMonthYear(ym: YearMonth): String {
            return "${MONTH_FULL_ID[ym.monthValue - 1]} ${ym.year}"
        }
    }

    fun today(): LocalDate = Instant.now(clock).atZone(zoneIdProvider()).toLocalDate()

    fun resolve(
        timeframe: Timeframe,
        stepOffset: Int = 0,
        anchorDate: LocalDate = today()
    ): ResolvedDateRange {
        val zone = zoneIdProvider()
        val (start, end, label) = when (timeframe) {
            Timeframe.DAILY -> {
                val target = anchorDate.plusDays(stepOffset.toLong())
                Triple(target, target, formatDayMonthYear(target))
            }

            Timeframe.WEEKLY -> {
                val (s, e) = resolveCalendarMonthWeeklyBucket(anchorDate, stepOffset)
                val ddStart = s.dayOfMonth.toString().padStart(2, '0')
                val ddEnd = e.dayOfMonth.toString().padStart(2, '0')
                val mon = MONTH_SHORT_ID[s.monthValue - 1]
                Triple(s, e, "$ddStart–$ddEnd $mon ${s.year}")
            }

            Timeframe.MONTHLY -> {
                val ym = YearMonth.from(anchorDate).plusMonths(stepOffset.toLong())
                val s = ym.atDay(1)
                val e = ym.atEndOfMonth()
                Triple(s, e, formatMonthYear(ym))
            }

            Timeframe.THREE_MONTHS -> {
                val anchorYm = YearMonth.from(anchorDate).plusMonths(stepOffset.toLong() * 3L)
                val (s, e) = resolveThreeMonths(anchorYm)
                val startLbl = "${MONTH_SHORT_ID[s.monthValue - 1]} ${s.year}"
                val endLbl = "${MONTH_SHORT_ID[e.monthValue - 1]} ${e.year}"
                Triple(s, e, "$startLbl – $endLbl")
            }

            Timeframe.YEARLY -> {
                val targetYear = anchorDate.year + stepOffset
                val s = LocalDate.of(targetYear, 1, 1)
                val e = LocalDate.of(targetYear, 12, 31)
                Triple(s, e, "Tahun $targetYear")
            }
        }

        val startEpoch = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val endEpochExclusive = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        return ResolvedDateRange(
            timeframe = timeframe,
            startDate = start,
            endDate = end,
            startEpochMs = startEpoch,
            endEpochMsExclusive = endEpochExclusive,
            label = label,
            stepOffset = stepOffset,
            isCurrentPeriod = stepOffset == 0
        )
    }

    fun resolvePrevious(range: ResolvedDateRange, anchorDate: LocalDate = today()): ResolvedDateRange {
        return resolve(range.timeframe, range.stepOffset - 1, anchorDate)
    }

    internal fun resolveCalendarMonthWeeklyBucket(
        anchorDate: LocalDate,
        stepOffset: Int
    ): Pair<LocalDate, LocalDate> {
        val currentBucket = when (anchorDate.dayOfMonth) {
            in 1..7 -> 0
            in 8..14 -> 1
            in 15..21 -> 2
            else -> 3
        }
        val linearIndex = anchorDate.year * 48 + (anchorDate.monthValue - 1) * 4 + currentBucket + stepOffset
        val targetYear = Math.floorDiv(linearIndex, 48)
        val remainder = Math.floorMod(linearIndex, 48)
        val targetMonth = (remainder / 4) + 1
        val targetBucket = remainder % 4
        val ym = YearMonth.of(targetYear, targetMonth)

        val startDay = when (targetBucket) {
            0 -> 1
            1 -> 8
            2 -> 15
            else -> 22
        }
        val endDay = when (targetBucket) {
            0 -> 7
            1 -> 14
            2 -> 21
            else -> ym.lengthOfMonth()
        }
        return ym.atDay(startDay) to ym.atDay(endDay)
    }

    internal fun resolveThreeMonths(anchorMonth: YearMonth): Pair<LocalDate, LocalDate> {
        val startMonth = anchorMonth.minusMonths(2)
        return startMonth.atDay(1) to anchorMonth.atEndOfMonth()
    }
}
