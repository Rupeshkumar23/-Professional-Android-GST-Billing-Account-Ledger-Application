package com.example.domain.model

import java.math.BigDecimal
import java.math.RoundingMode

data class GstBreakdown(
    val taxablePaise: Long,
    val sgstRateBps: Int,
    val sgstPaise: Long,
    val cgstRateBps: Int,
    val cgstPaise: Long,
    val grandTotalPaise: Long
)

object GstCalculator {

    private val TEN_THOUSAND = BigDecimal(10_000)

    /**
     * Computes exact SGST, CGST, and Grand Total in integer paise using BigDecimal HALF_UP rounding.
     * sgstRateBps = 900 represents 9.00%.
     */
    fun calculate(
        taxablePaise: Long,
        sgstRateBps: Int = 900,
        cgstRateBps: Int = 900
    ): GstBreakdown {
        val safeTaxable = taxablePaise.coerceAtLeast(0L)
        val safeSgstRate = sgstRateBps.coerceIn(0, 10_000)
        val safeCgstRate = cgstRateBps.coerceIn(0, 10_000)

        val taxableBd = BigDecimal(safeTaxable)
        val sgstPaise = taxableBd
            .multiply(BigDecimal(safeSgstRate))
            .divide(TEN_THOUSAND, 0, RoundingMode.HALF_UP)
            .longValueExact()

        val cgstPaise = taxableBd
            .multiply(BigDecimal(safeCgstRate))
            .divide(TEN_THOUSAND, 0, RoundingMode.HALF_UP)
            .longValueExact()

        val grandTotalPaise = safeTaxable + sgstPaise + cgstPaise

        return GstBreakdown(
            taxablePaise = safeTaxable,
            sgstRateBps = safeSgstRate,
            sgstPaise = sgstPaise,
            cgstRateBps = safeCgstRate,
            cgstPaise = cgstPaise,
            grandTotalPaise = grandTotalPaise
        )
    }

    /**
     * Infers effective tax rate in basis points from an imported historical bill's taxable & tax amounts.
     * Falls back to defaultRateBps if taxable is 0.
     */
    fun inferRateBps(taxablePaise: Long, taxPaise: Long, defaultRateBps: Int = 900): Int {
        if (taxablePaise <= 0L) return defaultRateBps
        return BigDecimal(taxPaise)
            .multiply(TEN_THOUSAND)
            .divide(BigDecimal(taxablePaise), 0, RoundingMode.HALF_UP)
            .toInt()
            .coerceIn(0, 10_000)
    }
}
