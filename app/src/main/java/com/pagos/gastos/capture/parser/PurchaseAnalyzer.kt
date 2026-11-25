package com.pagos.gastos.capture.parser

import com.pagos.gastos.domain.model.PackageFeedback

data class PurchaseAnalysis(val parsed: ParsedNotification, val classification: Classification)

/** Template parser first (when one exists for the package), generic reader otherwise. */
class PurchaseAnalyzer(
    private val templateParser: BankTemplateParser,
    private val genericParser: GenericPurchaseParser = GenericPurchaseParser()
) {
    fun analyze(input: NotificationInput, feedback: PackageFeedback? = null): PurchaseAnalysis {
        val parsed = templateParser.parse(input) ?: genericParser.parse(input)
        return PurchaseAnalysis(parsed, PurchaseClassifier.classify(parsed, feedback))
    }
}
