package com.example.domain.economy

import com.example.i18n.AppLanguage
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Official 1V1 CLUB Syrian Pound (الليرة السورية — SYP) currency formatter.
 * All balances remain stored strictly as integers to avoid floating-point drift.
 */
object SypCurrencyFormatter {

    fun formatNumber(amount: Int): String =
        NumberFormat.getIntegerInstance(Locale.US).format(amount)

    fun formatSyp(amount: Int, language: AppLanguage): String {
        val formatted = formatNumber(amount)
        return if (language == AppLanguage.AR) "$formatted ل.س" else "SYP $formatted"
    }

    fun formatSignedSyp(amount: Int, language: AppLanguage): String {
        val sign = if (amount >= 0) "+" else "-"
        val absNum = formatNumber(abs(amount))
        return if (language == AppLanguage.AR) "$sign$absNum ل.س" else "${sign}SYP $absNum"
    }

    fun unitShort(language: AppLanguage): String =
        if (language == AppLanguage.AR) "ل.س" else "SYP"

    fun unitTestShort(language: AppLanguage): String =
        if (language == AppLanguage.AR) "ل.س (تجريبي)" else "SYP (TEST)"

    fun formatTestSyp(amount: Int, language: AppLanguage): String {
        val formatted = formatNumber(amount)
        return if (language == AppLanguage.AR) "$formatted ل.س (تجريبي)" else "SYP $formatted (TEST)"
    }

    fun formatSignedTestSyp(amount: Int, language: AppLanguage): String {
        val sign = if (amount >= 0) "+" else "-"
        val absNum = formatNumber(abs(amount))
        return if (language == AppLanguage.AR) "$sign$absNum ل.س (تجريبي)" else "${sign}SYP $absNum (TEST)"
    }

    fun convertLegacyPointsToSyp(legacyPoints: Int, conversionRate: Double): Int {
        if (legacyPoints <= 0) return 0
        val safeRate = conversionRate.coerceIn(0.01, 100_000.0)
        return (legacyPoints.toDouble() * safeRate).roundToInt().coerceAtLeast(0)
    }
}
