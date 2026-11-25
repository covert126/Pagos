package com.pagos.gastos.domain.usecase

import com.pagos.gastos.capture.Deduplicator
import com.pagos.gastos.capture.parser.ConfidenceLevel
import com.pagos.gastos.capture.parser.NotificationInput
import com.pagos.gastos.capture.parser.PurchaseAnalyzer
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.repository.PackageFeedbackRepository
import javax.inject.Inject

sealed interface CaptureOutcome {
    /** High confidence: stored as PENDING_CATEGORY, ask for the category. */
    data class NeedsCategory(val expense: Expense) : CaptureOutcome

    /** Medium confidence: stored as PENDING_CONFIRMATION, ask "¿Fue una compra de $X?". */
    data class NeedsConfirmation(val expense: Expense) : CaptureOutcome

    data object Duplicate : CaptureOutcome

    data object Ignored : CaptureOutcome
}

/**
 * Turns a notification from an enabled app into an expense (or ignores it).
 * Runs fully on device; the notification text is never stored.
 */
class ProcessNotificationUseCase
@Inject
constructor(
    private val analyzer: PurchaseAnalyzer,
    private val expenses: ExpenseRepository,
    private val feedback: PackageFeedbackRepository
) {
    suspend operator fun invoke(input: NotificationInput, source: ExpenseSource = ExpenseSource.NOTIFICATION): CaptureOutcome {
        val analysis = analyzer.analyze(input, feedback.get(input.packageName))
        val amount = analysis.parsed.amount ?: return CaptureOutcome.Ignored
        val level = analysis.classification.level
        if (level == ConfidenceLevel.LOW) return CaptureOutcome.Ignored

        val recent = expenses.findBetween(input.postedAt.minus(Deduplicator.WINDOW), input.postedAt.plus(Deduplicator.WINDOW))
        val duplicate = Deduplicator.findDuplicate(amount.amountCents, amount.currency, input.postedAt, recent)
        if (duplicate != null) {
            // Wallet + bank notify the same purchase: keep the first one, but take the merchant if it lacked one.
            val merchant = analysis.parsed.merchant
            if (duplicate.merchant == null && merchant != null) expenses.update(duplicate.copy(merchant = merchant))
            return CaptureOutcome.Duplicate
        }

        val expense =
            Expense(
                amountCents = amount.amountCents,
                currency = amount.currency,
                merchant = analysis.parsed.merchant,
                occurredAt = input.postedAt,
                source = source,
                sourcePackage = input.packageName,
                status = if (level == ConfidenceLevel.HIGH) ExpenseStatus.PENDING_CATEGORY else ExpenseStatus.PENDING_CONFIRMATION,
                confidence = analysis.classification.confidence
            )
        val saved = expense.copy(id = expenses.insert(expense))
        return if (level == ConfidenceLevel.HIGH) CaptureOutcome.NeedsCategory(saved) else CaptureOutcome.NeedsConfirmation(saved)
    }
}

/** Answer to "¿Fue una compra de $X?". Learns from the answer for this package. */
class ConfirmPurchaseUseCase
@Inject
constructor(private val expenses: ExpenseRepository, private val feedback: PackageFeedbackRepository) {
    suspend operator fun invoke(expenseId: Long, wasPurchase: Boolean): Expense? {
        val expense = expenses.getById(expenseId) ?: return null
        val updated = expense.copy(status = if (wasPurchase) ExpenseStatus.PENDING_CATEGORY else ExpenseStatus.DISCARDED)
        expenses.update(updated)
        expense.sourcePackage?.let { feedback.record(it, confirmed = wasPurchase) }
        return updated
    }
}

class DiscardExpenseUseCase
@Inject
constructor(private val expenses: ExpenseRepository, private val feedback: PackageFeedbackRepository) {
    suspend operator fun invoke(expenseId: Long) {
        val expense = expenses.getById(expenseId) ?: return
        expenses.update(expense.copy(status = ExpenseStatus.DISCARDED))
        if (expense.source != ExpenseSource.MANUAL) expense.sourcePackage?.let { feedback.record(it, confirmed = false) }
    }
}
