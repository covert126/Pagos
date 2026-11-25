package com.pagos.gastos.capture.parser

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class MerchantExtractorTest {
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        delimiter = '|',
        value = [
            "Compra aprobada por \$25.000 en EXITO con tu tarjeta ****1234 | EXITO",
            "Compra por \$25.000,00 en EXITO CALLE 80 12:30. 22/11/2026 T.Cred *1234 | EXITO CALLE 80",
            "Pagaste 48.000 COP. Comercio: RESTAURANTE PRUEBA. Fecha 22/11/2026 | RESTAURANTE PRUEBA",
            "Pagaste \$15.000 a PANADERIA DEMO | PANADERIA DEMO",
            "Compra en Tienda D1 el 21/11/2026 por \$9.900 | Tienda D1",
            "Compraste en  NETFLIX.COM   con tu tarjeta | NETFLIX.COM"
        ]
    )
    fun `extracts merchant`(text: String, merchant: String) {
        assertEquals(merchant, MerchantExtractor.extract(text))
    }

    @Test
    fun `skips generic words after en`() {
        assertEquals("DEMO", MerchantExtractor.extract("Compra en linea aprobada en DEMO"))
    }

    @Test
    fun `returns null when there is no merchant`() {
        assertNull(MerchantExtractor.extract("Compra aprobada por \$25.000 con tu tarjeta ****1234"))
        assertNull(MerchantExtractor.extract("Compra aprobada a las 10:30"))
    }

    @Test
    fun `clean removes card, dates and times`() {
        assertEquals("EXITO", MerchantExtractor.clean("  EXITO ****1234 22/11/2026 10:30 am "))
    }
}
