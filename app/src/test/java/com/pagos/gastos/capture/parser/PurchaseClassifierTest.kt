package com.pagos.gastos.capture.parser

import com.pagos.gastos.domain.model.PackageFeedback
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PurchaseClassifierTest {
    private fun parsed(
        keyword: Boolean = true,
        amount: Boolean = true,
        merchant: Boolean = true,
        template: Boolean = false,
        discard: Boolean = false
    ) = ParsedNotification(
        amount = if (amount) ParsedAmount(2_500_000, "COP") else null,
        merchant = if (merchant) "EXITO" else null,
        signals = ParseSignals(keyword, discard, template)
    )

    @Test
    fun `keyword + amount + merchant is high`() {
        val result = PurchaseClassifier.classify(parsed())
        assertEquals(ConfidenceLevel.HIGH, result.level)
        assertEquals(0.9f, result.confidence, 0.001f)
    }

    @Test
    fun `keyword + amount without merchant is exactly high threshold`() {
        assertEquals(ConfidenceLevel.HIGH, PurchaseClassifier.classify(parsed(merchant = false)).level)
    }

    @Test
    fun `amount + merchant without keyword is medium`() {
        assertEquals(ConfidenceLevel.MEDIUM, PurchaseClassifier.classify(parsed(keyword = false)).level)
    }

    @Test
    fun `discard word makes it low`() {
        assertEquals(ConfidenceLevel.LOW, PurchaseClassifier.classify(parsed(discard = true, template = true)).level)
    }

    @Test
    fun `no amount is always low`() {
        assertEquals(ConfidenceLevel.LOW, PurchaseClassifier.classify(parsed(amount = false, template = true)).level)
    }

    @Test
    fun `template match adds confidence`() {
        // amount 0.3 + template 0.3 = 0.6 -> medium; with purchase keyword -> high
        assertEquals(ConfidenceLevel.MEDIUM, PurchaseClassifier.classify(parsed(keyword = false, merchant = false, template = true)).level)
        assertEquals(ConfidenceLevel.HIGH, PurchaseClassifier.classify(parsed(merchant = false, template = true)).level)
    }

    @Test
    fun `learned feedback adjusts the score`() {
        val trusted = PackageFeedback("pkg", confirmedCount = 9, discardedCount = 1)
        val noisy = PackageFeedback("pkg", confirmedCount = 0, discardedCount = 5)
        // 0.3 + 0.2 = 0.5 (medium) -> +0.1 = 0.6 still medium; keyword+amount 0.7 -> -0.1 = 0.6 medium
        assertEquals(0.6f, PurchaseClassifier.classify(parsed(keyword = false), trusted).confidence, 0.001f)
        assertEquals(ConfidenceLevel.MEDIUM, PurchaseClassifier.classify(parsed(merchant = false), noisy).level)
    }
}
