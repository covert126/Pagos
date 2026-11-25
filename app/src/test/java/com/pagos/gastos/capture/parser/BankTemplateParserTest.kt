package com.pagos.gastos.capture.parser

import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BankTemplateParserTest {
    private val parser =
        BankTemplateParser(
            listOf(
                BankTemplate(
                    bank = "Ejemplo",
                    packages = listOf("com.ejemplo.banco"),
                    purchaseRegex = "(?i)compra por \\$?(?<amount>[\\d.,]+) en (?<merchant>.+?) (?:el|con)",
                    excludeRegex = "(?i)rechazad|codigo"
                )
            )
        )

    private fun input(pkg: String, text: String) = NotificationInput(pkg, "Banco", text, null, Instant.EPOCH)

    @Test
    fun `matches template and extracts groups`() {
        val result = parser.parse(input("com.ejemplo.banco", "Compra por \$25.000 en EXITO con tu tarjeta"))!!
        assertEquals(2_500_000L, result.amount?.amountCents)
        assertEquals("EXITO", result.merchant)
        assertTrue(result.signals.templateMatched)
        assertEquals(ConfidenceLevel.HIGH, PurchaseClassifier.classify(result).level)
    }

    @Test
    fun `exclude regex marks it as discard`() {
        val result = parser.parse(input("com.ejemplo.banco", "Compra por \$25.000 en EXITO rechazada"))!!
        assertEquals(ConfidenceLevel.LOW, PurchaseClassifier.classify(result).level)
    }

    @Test
    fun `returns null for unknown packages or non matching text`() {
        assertNull(parser.parse(input("com.otro", "Compra por \$25.000 en EXITO con tarjeta")))
        assertNull(parser.parse(input("com.ejemplo.banco", "Hola")))
    }

    @Test
    fun `analyzer falls back to generic parser`() {
        val analysis = PurchaseAnalyzer(parser).analyze(input("com.ejemplo.banco", "Pagaste \$9.900 a DEMO"))
        assertEquals(990_000L, analysis.parsed.amount?.amountCents)
        assertEquals(false, analysis.parsed.signals.templateMatched)
    }

    @Test
    fun `asset json is valid`() {
        val file = BankTemplateJson.decode(java.io.File("src/main/assets/bank_templates.json").readText())
        assertEquals(1, file.version)
        file.templates.forEach { Regex(it.purchaseRegex) }
    }
}
