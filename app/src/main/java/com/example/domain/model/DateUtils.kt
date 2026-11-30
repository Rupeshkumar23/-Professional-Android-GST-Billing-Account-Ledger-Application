package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object DateUtils {

    private val isoFormatPattern = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val dmyDotPattern = Regex("""^(\d{1,2})[./-](\d{1,2})[./-](\d{4})$""")
    private val ymdSlashPattern = Regex("""^(\d{4})[./-](\d{1,2})[./-](\d{1,2})$""")

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentYearMonthIso(): String = todayIso().substring(0, 7)

    fun currentYearIso(): String = todayIso().substring(0, 4)

    fun formatIso(year: Int, month: Int, day: Int): String {
        return "%04d-%02d-%02d".format(Locale.US, year, month, day)
    }

    /**
     * Converts internal ISO "YYYY-MM-DD" to display/Excel "DD.MM.YYYY".
     */
    fun isoToDisplay(iso: String): String {
        if (!isoFormatPattern.matches(iso)) return iso
        val parts = iso.split("-")
        return "${parts[2]}.${parts[1]}.${parts[0]}"
    }

    /**
     * Converts "YYYY-MM-DD" to epoch milliseconds (UTC start of day) for Material DatePicker.
     */
    fun isoToUtcMillis(iso: String): Long? {
        val parts = iso.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        return cal.timeInMillis
    }

    fun utcMillisToIso(millis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        return formatIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Parses DD.MM.YYYY (primary Excel format), DD/MM/YYYY, DD-MM-YYYY, YYYY-MM-DD,
     * or Excel numeric serial dates (e.g., 46328 -> 2026-11-02) into ISO "YYYY-MM-DD".
     */
    fun parseToIsoOrNull(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        dmyDotPattern.matchEntire(trimmed)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return null
            val month = match.groupValues[2].toIntOrNull() ?: return null
            val year = match.groupValues[3].toIntOrNull() ?: return null
            return if (isValidDate(year, month, day)) formatIso(year, month, day) else null
        }

        ymdSlashPattern.matchEntire(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull() ?: return null
            val month = match.groupValues[2].toIntOrNull() ?: return null
            val day = match.groupValues[3].toIntOrNull() ?: return null
            return if (isValidDate(year, month, day)) formatIso(year, month, day) else null
        }

        // Check Excel numeric date serial (e.g., "46328" or "46328.0")
        val numeric = trimmed.toDoubleOrNull()
        if (numeric != null && numeric >= 1.0 && numeric <= 2958465.0) {
            return excelSerialToIso(numeric.toInt())
        }

        return null
    }

    /**
     * Converts Excel 1900-based serial date number to ISO YYYY-MM-DD.
     * Note: Excel erroneously treats 1900 as a leap year (serial 60 = 1900-02-29),
     * so for serial >= 61 days are counted from 1899-12-30.
     */
    fun excelSerialToIso(serial: Int): String? {
        if (serial < 1) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(1899, Calendar.DECEMBER, if (serial >= 60) 30 else 31, 0, 0, 0)
            add(Calendar.DAY_OF_YEAR, serial)
        }
        return formatIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun isValidDate(year: Int, month: Int, day: Int): Boolean {
        if (year < 1900 || year > 2100 || month !in 1..12 || day !in 1..31) return false
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            isLenient = false
            clear()
            set(year, month - 1, day)
        }
        return try {
            cal.timeInMillis
            true
        } catch (_: Exception) {
            false
        }
    }

    fun formatMonthLabel(yearMonth: String): String {
        val parts = yearMonth.split("-")
        if (parts.size != 2) return yearMonth
        val y = parts[0].toIntOrNull() ?: return yearMonth
        val m = parts[1].toIntOrNull() ?: return yearMonth
        val cal = Calendar.getInstance().apply {
            clear()
            set(y, m - 1, 1)
        }
        return SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(cal.time)
    }

    fun formatTimestamp(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(millis)
    }
}
