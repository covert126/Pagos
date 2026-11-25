package com.pagos.gastos.capture.parser

/**
 * Extracts money amounts written in Colombian (and US) formats:
 * `$25.000`, `$ 25.000,00`, `$25,000.00`, `COP 25000`, `25.000 COP`, `USD 12.50`.
 * Amounts are returned as Long cents — never Double.
 */
object AmountExtractor {
    private const val NUMBER = """\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?"""
    private val PREFIXED = Regex("""(US\$|USD|COP|\$)\s?($NUMBER)(?!\d)""", RegexOption.IGNORE_CASE)
    private val SUFFIXED =
        Regex("""(?<![\d.,$])($NUMBER)\s?(COP|USD|pesos|d[oó]lares)\b""", RegexOption.IGNORE_CASE)
    private val BALANCE_CONTEXT = Regex("saldo|cupo|disponible", RegexOption.IGNORE_CASE)
    private const val CONTEXT_WINDOW = 25
    private const val MAX_INTEGER_DIGITS = 13

    fun extract(text: String): ParsedAmount? {
        val candidates =
            buildList {
                PREFIXED.findAll(text).forEach {
                    add(Candidate(it.range.first, it.groupValues[2], currencyOf(it.groupValues[1])))
                }
                SUFFIXED.findAll(text).forEach {
                    add(Candidate(it.range.first, it.groupValues[1], currencyOf(it.groupValues[2])))
                }
            }.sortedBy { it.position }

        val ordered = candidates.filterNot { isBalance(text, it.position) } + candidates.filter { isBalance(text, it.position) }
        for (candidate in ordered) {
            val cents = parseNumber(candidate.number) ?: continue
            return ParsedAmount(cents, candidate.currency)
        }
        return null
    }

    /**
     * Parses a number string into cents.
     * Rule: with both `,` and `.`, the last separator (followed by 1–2 digits) is the decimal one.
     * With a single separator type: repeated or followed by 3 digits → thousands; 1–2 digits → decimals.
     */
    fun parseNumber(raw: String): Long? {
        val number = raw.trim()
        if (number.isEmpty() || number.any { !it.isDigit() && it != '.' && it != ',' }) return null
        val lastSep = number.indexOfLast { it == '.' || it == ',' }
        var integerPart = number
        var decimalPart = ""
        if (lastSep >= 0) {
            val sep = number[lastSep]
            val digitsAfter = number.length - lastSep - 1
            val isDecimal = digitsAfter in 1..2 && (number.count { it == sep } == 1)
            if (isDecimal) {
                integerPart = number.substring(0, lastSep)
                decimalPart = number.substring(lastSep + 1)
            }
        }
        val units = integerPart.filter { it.isDigit() }.trimStart('0').ifEmpty { "0" }
        if (units.length > MAX_INTEGER_DIGITS) return null
        val cents = units.toLong() * 100 + decimalPart.padEnd(2, '0').toLong()
        return cents.takeIf { it > 0 }
    }

    private fun currencyOf(marker: String): String = when {
        marker.contains("US", ignoreCase = true) -> "USD"
        marker.contains("lares", ignoreCase = true) -> "USD"
        else -> "COP"
    }

    private fun isBalance(text: String, position: Int): Boolean {
        val start = (position - CONTEXT_WINDOW).coerceAtLeast(0)
        return BALANCE_CONTEXT.containsMatchIn(text.substring(start, position))
    }

    private data class Candidate(val position: Int, val number: String, val currency: String)
}
