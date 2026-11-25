package com.pagos.gastos.capture.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BankTemplate(val bank: String, val packages: List<String>, val purchaseRegex: String, val excludeRegex: String? = null)

@Serializable
data class BankTemplateFile(val version: Int, val templates: List<BankTemplate>)

object BankTemplateJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(content: String): BankTemplateFile = json.decodeFromString(BankTemplateFile.serializer(), content)
}

/**
 * Per-bank templates (higher precision). Regex named groups: `amount` (required),
 * `merchant` and `currency` (optional). Returns null when no template applies so the
 * caller falls back to [GenericPurchaseParser].
 */
class BankTemplateParser(templates: List<BankTemplate>) : NotificationParser {
    private val byPackage: Map<String, List<CompiledTemplate>> =
        templates
            .flatMap { t -> t.packages.map { it to CompiledTemplate(t) } }
            .groupBy({ it.first }, { it.second })

    val knownPackages: Set<String> get() = byPackage.keys

    override fun parse(input: NotificationInput): ParsedNotification? {
        val templates = byPackage[input.packageName] ?: return null
        val text = input.fullText
        val normalized = TextNormalizer.normalize(text)
        for (template in templates) {
            if (template.exclude?.containsMatchIn(text) == true) {
                return ParsedNotification(
                    amount = null,
                    merchant = null,
                    signals = ParseSignals(PurchaseKeywords.hasPurchase(normalized), hasDiscardKeyword = true, templateMatched = true)
                )
            }
            val match = template.purchase.find(text) ?: continue
            val currency = if (match.groupOrNull("currency")?.contains("US", ignoreCase = true) == true) "USD" else "COP"
            val amount = match.groupOrNull("amount")?.let { AmountExtractor.parseNumber(it) }
            return ParsedNotification(
                amount = amount?.let { ParsedAmount(it, currency) },
                merchant = match.groupOrNull("merchant")?.let { MerchantExtractor.clean(it) },
                signals =
                ParseSignals(
                    hasPurchaseKeyword = PurchaseKeywords.hasPurchase(normalized),
                    hasDiscardKeyword = PurchaseKeywords.hasDiscard(normalized),
                    templateMatched = true
                )
            )
        }
        return null
    }

    private fun MatchResult.groupOrNull(name: String): String? = runCatching { groups[name]?.value }.getOrNull()?.takeIf { it.isNotBlank() }

    private class CompiledTemplate(t: BankTemplate) {
        val purchase = Regex(t.purchaseRegex)
        val exclude = t.excludeRegex?.let { Regex(it) }
    }
}
