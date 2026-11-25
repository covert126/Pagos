package com.pagos.gastos.capture.parser

import java.io.File
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory

@Serializable
data class Expected(val isPurchase: Boolean, val amountCents: Long? = null, val merchant: String? = null, val currency: String? = null)

@Serializable
data class Fixture(val `package`: String, val title: String? = null, val text: String, val bigText: String? = null, val expected: Expected)

/**
 * Runs every fixture in src/test/resources/notifications/<bank>/<name>.json through the analyzer.
 * Goal: ≥ 95 % of purchases recognized and 0 false positives on OTP / received transfers.
 */
class NotificationFixturesTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val templates =
        BankTemplateJson.decode(File("src/main/assets/bank_templates.json").readText()).templates
    private val analyzer = PurchaseAnalyzer(BankTemplateParser(templates))

    private fun fixtures(): List<Pair<String, Fixture>> {
        val root = File(javaClass.classLoader!!.getResource("notifications")!!.toURI())
        return root
            .walkTopDown()
            .filter { it.isFile && it.extension == "json" }
            .sortedBy { it.path }
            .map { "${it.parentFile!!.name}/${it.nameWithoutExtension}" to json.decodeFromString(Fixture.serializer(), it.readText()) }
            .toList()
    }

    private fun analyze(f: Fixture) = analyzer.analyze(NotificationInput(f.`package`, f.title, f.text, f.bigText, Instant.EPOCH))

    @TestFactory
    fun `each fixture is parsed as expected`(): List<DynamicTest> = fixtures().map { (name, f) ->
        DynamicTest.dynamicTest(name) {
            val result = analyze(f)
            val isPurchase = result.classification.level != ConfidenceLevel.LOW
            assertEquals(f.expected.isPurchase, isPurchase, "isPurchase (confidence=${result.classification.confidence})")
            if (f.expected.isPurchase) {
                f.expected.amountCents?.let { assertEquals(it, result.parsed.amount?.amountCents, "amountCents") }
                f.expected.currency?.let { assertEquals(it, result.parsed.amount?.currency, "currency") }
                f.expected.merchant?.let { assertEquals(it, result.parsed.merchant, "merchant") }
            }
        }
    }

    @TestFactory
    fun `recognition rate goal`(): List<DynamicTest> {
        val all = fixtures().map { it.second }
        val purchases = all.filter { it.expected.isPurchase }
        val nonPurchases = all.filterNot { it.expected.isPurchase }
        return listOf(
            DynamicTest.dynamicTest("≥ 95 % purchases recognized") {
                val recognized = purchases.count { analyze(it).classification.level != ConfidenceLevel.LOW }
                assertTrue(recognized * 100 >= purchases.size * 95, "$recognized / ${purchases.size}")
            },
            DynamicTest.dynamicTest("0 false positives") {
                val falsePositives = nonPurchases.filter { analyze(it).classification.level != ConfidenceLevel.LOW }
                assertTrue(falsePositives.isEmpty(), "false positives: ${falsePositives.map { it.text }}")
            }
        )
    }
}
