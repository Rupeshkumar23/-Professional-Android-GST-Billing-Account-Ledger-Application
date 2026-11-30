package com.example.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object CurrencyUtils {

    private val HUNDRED = BigDecimal(100)

    /**
     * Parses a decimal currency string (e.g., "1000", "1,99,607.12", "₹ 1,180.00")
     * into exact integer paise using BigDecimal with HALF_UP rounding.
     * Returns null if the string is not a valid non-negative number.
     */
    fun parseToPaiseOrNull(raw: String): Long? {
        val cleaned = raw
            .replace("₹", "")
            .replace("INR", "", ignoreCase = true)
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(HUNDRED)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses a percentage string (e.g. "9", "9.0", "2.5") into basis points (bps).
     * 9% -> 900 bps, 2.5% -> 250 bps.
     */
    fun parsePercentToBpsOrNull(raw: String): Int? {
        val cleaned = raw.replace("%", "").trim()
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO || bd > BigDecimal(100)) return null
            bd.multiply(HUNDRED)
                .setScale(0, RoundingMode.HALF_UP)
                .intValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun bpsToDisplayPercent(bps: Int): String {
        val bd = BigDecimal(bps).divide(HUNDRED, 2, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (bd.scale() <= 0) "${bd.toPlainString()}%" else "${bd.toPlainString()}%"
    }

    fun bpsToInputString(bps: Int): String {
        val bd = BigDecimal(bps).divide(HUNDRED, 2, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }

    /**
     * Formats integer paise into Indian Rupee numbering format: ₹1,99,607.12
     */
    fun formatInr(paise: Long, symbol: String = "₹"): String {
        val isNegative = paise < 0
        val absPaise = kotlin.math.abs(paise)
        val rupees = absPaise / 100
        val remPaise = absPaise % 100

        val formattedRupees = formatIndianGrouping(rupees)
        val paiseStr = remPaise.toString().padStart(2, '0')
        val prefix = if (isNegative) "-$symbol" else symbol
        return "$prefix$formattedRupees.$paiseStr"
    }

    /**
     * Formats integer paise into plain decimal string for editable text fields or Excel numeric cells.
     */
    fun paiseToPlainDecimal(paise: Long): String {
        val bd = BigDecimal(paise).divide(HUNDRED, 2, RoundingMode.UNNECESSARY)
        return bd.toPlainString()
    }

    fun paiseToDouble(paise: Long): Double {
        return BigDecimal(paise).divide(HUNDRED, 2, RoundingMode.UNNECESSARY).toDouble()
    }

    private fun formatIndianGrouping(number: Long): String {
        val digits = number.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in remaining.length - 1 downTo 0) {
            sb.append(remaining[i])
            count++
            if (count == 2 && i != 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().toString() + "," + lastThree
    }

    fun formatSharePercent(partPaise: Long, totalPaise: Long): String {
        if (totalPaise <= 0L) return "0.0%"
        val pct = BigDecimal(partPaise)
            .multiply(HUNDRED)
            .divide(BigDecimal(totalPaise), 1, RoundingMode.HALF_UP)
        val df = DecimalFormat("0.0", DecimalFormatSymbols(Locale.US))
        return "${df.format(pct)}%"
    }
}
