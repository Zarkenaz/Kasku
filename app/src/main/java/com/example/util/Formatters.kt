package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val indonesianLocale = Locale("in", "ID")

    private val rupiahSymbols = DecimalFormatSymbols(indonesianLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val integerFormatter = DecimalFormat("#,###", rupiahSymbols)

    private val monthNamesFull = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    private val monthNamesShort = listOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    fun formatRupiah(amount: Long, showSign: Boolean = false): String {
        val absFormatted = integerFormatter.format(abs(amount))
        return when {
            amount < 0 -> "-Rp $absFormatted"
            showSign && amount > 0 -> "+Rp $absFormatted"
            else -> "Rp $absFormatted"
        }
    }

    fun formatRupiahCompact(amount: Long): String {
        val absVal = abs(amount).toDouble()
        val prefix = if (amount < 0) "-Rp " else "Rp "
        return when {
            absVal >= 1_000_000_000 -> String.format(indonesianLocale, "%s%.1f M", prefix, absVal / 1_000_000_000)
            absVal >= 1_000_000 -> String.format(indonesianLocale, "%s%.1f jt", prefix, absVal / 1_000_000)
            absVal >= 1_000 -> String.format(indonesianLocale, "%s%.0f rb", prefix, absVal / 1_000)
            else -> formatRupiah(amount)
        }
    }

    fun currentYearMonth(): String {
        val cal = Calendar.getInstance()
        return yearMonthFrom(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun yearMonthFrom(year: Int, month1Based: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, month1Based)
    }

    fun yearMonthFromTimestamp(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        return yearMonthFrom(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
        val (year, month) = parseYearMonth(yearMonth)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return yearMonthFrom(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun parseYearMonth(yearMonth: String): Pair<Int, Int> {
        val parts = yearMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12)
            ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
        return year to month
    }

    fun monthBounds(yearMonth: String): Pair<Long, Long> {
        val (year, month) = parseYearMonth(yearMonth)
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val end = Calendar.getInstance().apply {
            timeInMillis = start
            add(Calendar.MONTH, 1)
        }.timeInMillis

        return start to end
    }

    fun daysRemainingInMonth(yearMonth: String): Int {
        val (year, month) = parseYearMonth(yearMonth)
        val today = Calendar.getInstance()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return if (today.get(Calendar.YEAR) == year && today.get(Calendar.MONTH) + 1 == month) {
            (maxDay - today.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
        } else {
            maxDay
        }
    }

    fun formatMonthLabel(yearMonth: String): String {
        val (year, month) = parseYearMonth(yearMonth)
        return "${monthNamesFull[month - 1]} $year"
    }

    fun formatMonthShort(yearMonth: String): String {
        val (_, month) = parseYearMonth(yearMonth)
        return monthNamesShort[month - 1]
    }

    fun formatDateGroupHeader(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return when {
            isSameDay(cal, today) -> "Hari ini"
            isSameDay(cal, yesterday) -> "Kemarin"
            else -> {
                val day = cal.get(Calendar.DAY_OF_MONTH)
                val month = monthNamesShort[cal.get(Calendar.MONTH)]
                val year = cal.get(Calendar.YEAR)
                "$day $month $year"
            }
        }
    }

    fun formatTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        return sdf.format(Date(timestamp))
    }

    fun formatDateTimeShort(timestamp: Long): String {
        if (timestamp <= 0L) return "Belum pernah"
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val today = Calendar.getInstance()
        return if (isSameDay(cal, today)) {
            "Hari ini, ${formatTime(timestamp)}"
        } else {
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val month = monthNamesShort[cal.get(Calendar.MONTH)]
            "$day $month, ${formatTime(timestamp)}"
        }
    }

    fun formatCsvDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return sdf.format(Date(timestamp))
    }

    fun dayStartKey(timestamp: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    fun parseNumericRupiah(input: String): Long? {
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return digits.toLongOrNull()
    }
}
