package com.pagos.gastos.capture.parser

import com.pagos.gastos.domain.model.PackageFeedback

enum class ConfidenceLevel { HIGH, MEDIUM, LOW }

data class Classification(val confidence: Float, val level: ConfidenceLevel)

/**
 * Confidence score 0–1: purchase word +0.4, valid amount +0.3, merchant +0.2,
 * bank template +0.3, discard word −1. High ≥ 0.7, medium 0.4–0.7, otherwise low.
 * Learned feedback per package (confirm/discard history) adjusts the score by ±0.1.
 * Without an amount a notification can never be stored as a purchase.
 */
object PurchaseClassifier {
    const val HIGH_THRESHOLD = 0.7f
    const val MEDIUM_THRESHOLD = 0.4f
    private const val MIN_FEEDBACK_SAMPLES = 3
    private const val FEEDBACK_ADJUSTMENT = 0.1f
    private const val EPSILON = 0.0001f

    // Score weights (see CLAUDE.md §4 "Confianza").
    private const val WEIGHT_PURCHASE_KEYWORD = 0.4f
    private const val WEIGHT_AMOUNT = 0.3f
    private const val WEIGHT_MERCHANT = 0.2f
    private const val WEIGHT_TEMPLATE = 0.3f
    private const val PENALTY_DISCARD_KEYWORD = 1f

    // Learned per-package feedback: mostly confirmed / mostly discarded.
    private const val FEEDBACK_HIGH_RATIO = 0.8f
    private const val FEEDBACK_LOW_RATIO = 0.2f

    fun classify(parsed: ParsedNotification, feedback: PackageFeedback? = null): Classification {
        var score = 0f
        if (parsed.signals.hasPurchaseKeyword) score += WEIGHT_PURCHASE_KEYWORD
        if (parsed.amount != null) score += WEIGHT_AMOUNT
        if (parsed.merchant != null) score += WEIGHT_MERCHANT
        if (parsed.signals.templateMatched) score += WEIGHT_TEMPLATE
        if (parsed.signals.hasDiscardKeyword) score -= PENALTY_DISCARD_KEYWORD
        if (parsed.amount != null && !parsed.signals.hasDiscardKeyword) score += feedbackAdjustment(feedback)

        val confidence = score.coerceIn(0f, 1f)
        val level =
            when {
                parsed.amount == null -> ConfidenceLevel.LOW
                confidence + EPSILON >= HIGH_THRESHOLD -> ConfidenceLevel.HIGH
                confidence + EPSILON >= MEDIUM_THRESHOLD -> ConfidenceLevel.MEDIUM
                else -> ConfidenceLevel.LOW
            }
        return Classification(confidence, level)
    }

    private fun feedbackAdjustment(feedback: PackageFeedback?): Float {
        if (feedback == null) return 0f
        val total = feedback.confirmedCount + feedback.discardedCount
        if (total < MIN_FEEDBACK_SAMPLES) return 0f
        val ratio = feedback.confirmedCount.toFloat() / total
        return when {
            ratio >= FEEDBACK_HIGH_RATIO -> FEEDBACK_ADJUSTMENT
            ratio <= FEEDBACK_LOW_RATIO -> -FEEDBACK_ADJUSTMENT
            else -> 0f
        }
    }
}
