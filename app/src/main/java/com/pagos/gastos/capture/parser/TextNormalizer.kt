package com.pagos.gastos.capture.parser

import java.text.Normalizer

object TextNormalizer {
    private val diacritics = "\\p{InCombiningDiacriticalMarks}+".toRegex()
    private val spaces = "\\s+".toRegex()

    /** Lowercase, strips accents (tildes) and collapses whitespace. */
    fun normalize(text: String): String = Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(diacritics, "")
        .lowercase()
        .replace(spaces, " ")
        .trim()
}
