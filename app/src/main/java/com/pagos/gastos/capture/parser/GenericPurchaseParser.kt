package com.pagos.gastos.capture.parser

/** Generic reader: works with any bank/wallet using keywords + amount + merchant heuristics. */
class GenericPurchaseParser : NotificationParser {
    override fun parse(input: NotificationInput): ParsedNotification {
        val text = input.fullText
        val normalized = TextNormalizer.normalize(text)
        return ParsedNotification(
            amount = AmountExtractor.extract(text),
            merchant = MerchantExtractor.extract(input.body) ?: input.title?.let { MerchantExtractor.extract(it) },
            signals =
            ParseSignals(
                hasPurchaseKeyword = PurchaseKeywords.hasPurchase(normalized),
                hasDiscardKeyword = PurchaseKeywords.hasDiscard(normalized),
                templateMatched = false
            )
        )
    }
}
