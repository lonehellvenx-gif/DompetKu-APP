package com.dompetku.app.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

data class FormattedInput(
    val displayText: String,
    val cursorPosition: Int,
    val rawValue: Long
)

/**
 * Single shared Indonesian Rupiah formatter (Locale id-ID, "Rp 1.250.000")
 * plus fixed-length balance masking (Work Item [1]).
 */
object CurrencyFormatter {
    private val ID_LOCALE = Locale("id", "ID")
    private const val MAX_DIGITS = 15

    /**
     * Fixed-length masked string so the real balance magnitude is never leaked visually.
     */
    const val MASKED_BALANCE = "Rp ••••••••"

    private fun newIntegerFormat(): DecimalFormat {
        val symbols = DecimalFormatSymbols(ID_LOCALE).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        return DecimalFormat("#,##0", symbols).apply {
            isGroupingUsed = true
            maximumFractionDigits = 0
        }
    }

    fun formatNumber(amount: Long): String {
        val sign = if (amount < 0L) "-" else ""
        return sign + newIntegerFormat().format(abs(amount))
    }

    fun formatIdr(amount: Long, showPlusSign: Boolean = false): String {
        val formattedAbs = newIntegerFormat().format(abs(amount))
        return when {
            amount < 0L -> "-Rp $formattedAbs"
            amount > 0L && showPlusSign -> "+Rp $formattedAbs"
            else -> "Rp $formattedAbs"
        }
    }

    fun formatBalance(amount: Long, isVisible: Boolean): String {
        return if (isVisible) formatIdr(amount) else MASKED_BALANCE
    }

    fun formatCompactIdr(amount: Long): String = CompactCurrencyFormatter.format(amount, includeCurrencyPrefix = true)

    fun parseRawAmount(input: String, allowNegative: Boolean = false): Long {
        if (input.isBlank()) return 0L
        val trimmed = input.trim()
        val isNegative = allowNegative && (trimmed.startsWith("-") || trimmed.startsWith("−"))
        val digitsOnly = buildString {
            for (ch in trimmed) {
                if (ch in '0'..'9') append(ch)
            }
        }
        val cleaned = digitsOnly.trimStart('0').take(MAX_DIGITS)
        if (cleaned.isEmpty()) return 0L
        val magnitude = cleaned.toLongOrNull() ?: 0L
        return if (magnitude == 0L) 0L else if (isNegative) -magnitude else magnitude
    }

    /**
     * T6: Toggles the sign of a signed IDR input field (used by the explicit +/- button on numeric keypads).
     */
    fun toggleSign(currentText: String): FormattedInput {
        val trimmed = currentText.trim()
        val currentlyNeg = trimmed.startsWith("-") || trimmed.startsWith("−")
        val rawMag = abs(parseRawAmount(trimmed, allowNegative = true))
        if (rawMag == 0L) {
            return if (currentlyNeg) {
                FormattedInput(displayText = "", cursorPosition = 0, rawValue = 0L)
            } else {
                FormattedInput(displayText = "-", cursorPosition = 1, rawValue = 0L)
            }
        }
        val nextVal = if (currentlyNeg) rawMag else -rawMag
        val display = formatNumber(nextVal)
        return FormattedInput(displayText = display, cursorPosition = display.length, rawValue = nextVal)
    }

    fun formatInputWithCursor(
        rawText: String,
        cursorPos: Int,
        allowNegative: Boolean = false
    ): FormattedInput {
        val safeCursor = cursorPos.coerceIn(0, rawText.length)
        val trimmedStart = rawText.trimStart()
        val hasMinus = allowNegative && (trimmedStart.startsWith("-") || trimmedStart.startsWith("−"))

        var digitsBeforeCursor = 0
        val rawDigits = StringBuilder()
        for (i in rawText.indices) {
            val ch = rawText[i]
            if (ch in '0'..'9') {
                rawDigits.append(ch)
                if (i < safeCursor) digitsBeforeCursor++
            }
        }

        if (rawDigits.isEmpty()) {
            return if (hasMinus) {
                FormattedInput(displayText = "-", cursorPosition = 1, rawValue = 0L)
            } else {
                FormattedInput(displayText = "", cursorPosition = 0, rawValue = 0L)
            }
        }

        val rawDigitsStr = rawDigits.toString()
        val firstNonZero = rawDigitsStr.indexOfFirst { it != '0' }
        val (cleanDigits, strippedZeros) = if (firstNonZero == -1) {
            "0" to (rawDigitsStr.length - 1)
        } else {
            rawDigitsStr.substring(firstNonZero) to firstNonZero
        }

        val cappedDigits = cleanDigits.take(MAX_DIGITS)
        val adjustedDigitsBeforeCursor = (digitsBeforeCursor - strippedZeros).coerceIn(0, cappedDigits.length)

        val magnitude = cappedDigits.toLongOrNull() ?: 0L
        val formattedAbs = newIntegerFormat().format(magnitude)
        val display = if (hasMinus && magnitude > 0L) "-$formattedAbs" else if (hasMinus && magnitude == 0L) "-" else formattedAbs

        var newCursor = if (hasMinus && display.startsWith("-")) 1 else 0
        if (adjustedDigitsBeforeCursor > 0) {
            var seenDigits = 0
            for (i in display.indices) {
                if (display[i] in '0'..'9') {
                    seenDigits++
                    if (seenDigits == adjustedDigitsBeforeCursor) {
                        newCursor = i + 1
                        break
                    }
                }
            }
        }

        val rawValue = if (magnitude == 0L) 0L else if (hasMinus) -magnitude else magnitude
        return FormattedInput(
            displayText = display,
            cursorPosition = newCursor.coerceIn(0, display.length),
            rawValue = rawValue
        )
    }
}

/**
 * Shared compact currency formatter for chart point labels and heatmap cells (Work Item [5]).
 * Examples (Indonesian id-ID): 1_250_000 -> "1,3jt", 1_200_000 -> "1,2jt", 350_000 -> "350rb", 25_000 -> "25rb".
 */
object CompactCurrencyFormatter {

    fun format(
        amount: Long,
        includeCurrencyPrefix: Boolean = false,
        showPlusSign: Boolean = false
    ): String {
        val sign = when {
            amount < 0L -> "-"
            amount > 0L && showPlusSign -> "+"
            else -> ""
        }
        val prefix = if (includeCurrencyPrefix) "Rp " else ""
        val absVal = abs(amount)

        val body = when {
            absVal >= 1_000_000_000L -> formatDecimalScaled(absVal, 1_000_000_000.0, "M")
            absVal >= 1_000_000L -> formatDecimalScaled(absVal, 1_000_000.0, "jt")
            absVal >= 10_000L -> "${Math.round(absVal / 1_000.0)}rb"
            absVal >= 1_000L -> formatDecimalScaled(absVal, 1_000.0, "rb")
            else -> absVal.toString()
        }
        return "$sign$prefix$body"
    }

    private fun formatDecimalScaled(absVal: Long, divisor: Double, suffix: String): String {
        val scaled = absVal.toDouble() / divisor
        val roundedTenth = Math.round(scaled * 10.0) / 10.0
        val whole = roundedTenth.toLong()
        return if (abs(roundedTenth - whole.toDouble()) < 0.05) {
            "${whole}$suffix"
        } else {
            val formatted = String.format(Locale.US, "%.1f", roundedTenth).replace('.', ',')
            "$formatted$suffix"
        }
    }
}

/**
 * Shared Indonesian weekday & date formatter (Locale id-ID) used consistently across
 * Transaction List headers (Work Item [10]) and XLSX/PDF exports (Work Item [14]).
 */
object IndonesianDateFormatter {
    private val MONTH_SHORT = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )
    private val MONTH_FULL = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    fun shortWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Sen"
        DayOfWeek.TUESDAY -> "Sel"
        DayOfWeek.WEDNESDAY -> "Rab"
        DayOfWeek.THURSDAY -> "Kam"
        DayOfWeek.FRIDAY -> "Jum"
        DayOfWeek.SATURDAY -> "Sab"
        DayOfWeek.SUNDAY -> "Min"
    }

    fun fullWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Senin"
        DayOfWeek.TUESDAY -> "Selasa"
        DayOfWeek.WEDNESDAY -> "Rabu"
        DayOfWeek.THURSDAY -> "Kamis"
        DayOfWeek.FRIDAY -> "Jumat"
        DayOfWeek.SATURDAY -> "Sabtu"
        DayOfWeek.SUNDAY -> "Minggu"
    }

    /**
     * Formats date as "Sen, 30 Nov 2026" (consistent across UI headers and export files).
     */
    fun shortMonth(monthValue: Int): String = MONTH_SHORT[(monthValue - 1).coerceIn(0, 11)]

    fun fullMonth(monthValue: Int): String = MONTH_FULL[(monthValue - 1).coerceIn(0, 11)]

    fun formatWeekdayDate(date: LocalDate): String {
        val wd = shortWeekday(date.dayOfWeek)
        val dd = date.dayOfMonth.toString().padStart(2, '0')
        return "$wd, $dd ${shortMonth(date.monthValue)} ${date.year}"
    }

    fun formatFullIndonesianDate(date: LocalDate): String {
        return "${fullWeekday(date.dayOfWeek)}, ${date.dayOfMonth} ${fullMonth(date.monthValue)} ${date.year}"
    }

    fun formatWeekdayDateFromIso(dateIso: String): String {
        return try {
            formatWeekdayDate(LocalDate.parse(dateIso.trim()))
        } catch (_: Exception) {
            dateIso
        }
    }
}
