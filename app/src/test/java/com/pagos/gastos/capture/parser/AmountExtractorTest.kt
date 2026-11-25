package com.pagos.gastos.capture.parser

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class AmountExtractorTest {
    @ParameterizedTest(name = "{0} -> {1} {2}")
    @CsvSource(
        delimiter = '|',
        value = [
            "Compra por \$25.000 en EXITO | 2500000 | COP",
            "Compra por \$ 25.000,00 en EXITO | 2500000 | COP",
            "Compra por \$25,000.00 en EXITO | 2500000 | COP",
            "Pago COP 25000 aprobado | 2500000 | COP",
            "Pago de 25.000 COP aprobado | 2500000 | COP",
            "Compra USD 12.50 en AMAZON | 1250 | USD",
            "Compra US\$12,50 en AMAZON | 1250 | USD",
            "Compra por \$1.200.000 en ALKOSTO | 120000000 | COP",
            "Compra por \$999 en TIENDA | 99900 | COP",
            "Compra por \$12.5 en TIENDA | 1250 | COP",
            "Compraste 48.000 pesos en DEMO | 4800000 | COP"
        ]
    )
    fun `extracts amount and currency`(text: String, cents: Long, currency: String) {
        val amount = AmountExtractor.extract(text)
        assertEquals(cents, amount?.amountCents)
        assertEquals(currency, amount?.currency)
    }

    @ParameterizedTest
    @CsvSource(value = ["Compra aprobada en EXITO", "Tu codigo es 123456", "Pago de \$0 en DEMO"])
    fun `returns null when there is no valid amount`(text: String) {
        assertNull(AmountExtractor.extract(text))
    }

    @org.junit.jupiter.api.Test
    fun `prefers purchase amount over balance`() {
        val amount = AmountExtractor.extract("Saldo disponible \$1.200.000. Compra por \$80.000 en DEMO")
        assertEquals(8_000_000L, amount?.amountCents)
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        value = [
            "25.000, 2500000",
            "25000, 2500000",
            "'25.000,50', 2500050",
            "'25,000.50', 2500050",
            "'1.234.567', 123456700",
            "'1,234,567', 123456700",
            "12.5, 1250",
            "'12,50', 1250"
        ]
    )
    fun `parses number formats into cents`(raw: String, cents: Long) {
        assertEquals(cents, AmountExtractor.parseNumber(raw))
    }
}
