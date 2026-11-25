package com.pagos.gastos.capture.parser

/**
 * Finds the merchant: text after `comercio:`, `en` or `a`, cleaned of dates, times,
 * masked card numbers (`****1234`), amounts and extra spaces. Returns null when nothing usable is found.
 */
object MerchantExtractor {
    private const val MAX_LENGTH = 40
    private val COMERCIO = Regex("""comercio\s*:\s*""", RegexOption.IGNORE_CASE)
    private val EN = Regex("""(?<!\p{L})en\s+""", RegexOption.IGNORE_CASE)
    private val A = Regex("""(?<![\p{L}\d])a\s+(?!las\b|la\b|los\b|tu\b|su\b)""", RegexOption.IGNORE_CASE)

    private val STOP =
        Regex(
            """\s(?:el|la|con|desde|por|hora|fecha|tarjeta|t\.?\s?cred\w*|t\.?\s?deb\w*""" +
                """|cuenta|a las|valor|aprobad[ao]|exitos[ao]|ref\w*)\b""" +
                """|[,;|\n]|\.\s|\.$|\*|\(""",
            RegexOption.IGNORE_CASE
        )
    private val DATE = Regex("""\b\d{1,4}[/-]\d{1,2}(?:[/-]\d{2,4})?\b""")
    private val TIME = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\s*(?:[ap]\.?\s?m\.?)?""", RegexOption.IGNORE_CASE)
    private val CARD = Regex("""\*+\s?\d{2,4}""")
    private val AMOUNT = Regex("""(?:US\$|USD|COP|\$)\s?[\d.,]+""", RegexOption.IGNORE_CASE)
    private val SPACES = Regex("""\s+""")
    private val GENERIC_PREFIXES =
        listOf("tu ", "su ", "linea", "internet", "establecimiento", "el comercio", "nuestra", "la app", "un ", "una ")

    fun extract(text: String): String? {
        for (marker in listOf(COMERCIO, EN, A)) {
            for (match in marker.findAll(text)) {
                val candidate = clean(cut(text.substring(match.range.last + 1)))
                if (candidate != null) return candidate
            }
        }
        return null
    }

    /** Cleans a raw merchant string (also used for template captures). */
    fun clean(raw: String): String? {
        val cleaned =
            raw
                .replace(CARD, " ")
                .replace(AMOUNT, " ")
                .replace(TIME, " ")
                .replace(DATE, " ")
                .replace(SPACES, " ")
                .trim()
                .trim('.', ',', ':', '-', ' ')
                .take(MAX_LENGTH)
                .trim()
        if (cleaned.length < 2 || cleaned.none { it.isLetter() }) return null
        val normalized = TextNormalizer.normalize(cleaned) + " "
        if (GENERIC_PREFIXES.any { normalized.startsWith(it) }) return null
        return cleaned
    }

    private fun cut(text: String): String {
        val stop = STOP.find(text)
        return if (stop != null) text.substring(0, stop.range.first) else text
    }
}
