package com.pagos.gastos.util

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Formats Long cents with es-CO conventions. COP is shown without decimals. */
object MoneyFormatter {
    private val LOCALE: Locale = Locale.forLanguageTag("es-CO")

    fun format(amountCents: Long, currency: String = "COP"): String {
        val format = NumberFormat.getCurrencyInstance(LOCALE)
        val cur = runCatching { Currency.getInstance(currency) }.getOrNull()
        if (cur != null) format.currency = cur
        val decimals = if (currency == "COP") 0 else 2
        format.minimumFractionDigits = decimals
        format.maximumFractionDigits = decimals
        val value = BigDecimal.valueOf(amountCents, 2)
        val text = format.format(value)
        return if (currency == "COP") text.replace("COP", "$").replace(" ", " ").replace("$ ", "$") else text
    }

    /** Parses user input ("25.000", "25000", "12,50") into cents; null when invalid. */
    fun parseInput(text: String): Long? {
        val clean = text.replace("$", "").replace(" ", "").trim()
        if (clean.isEmpty()) return null
        return com.pagos.gastos.capture.parser.AmountExtractor
            .parseNumber(clean)
    }
}
