package com.pagos.gastos.capture

import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import java.time.Duration
import java.time.Instant

/**
 * Same amount + same package (or bank) within 2 minutes → duplicate.
 * Also catches the same purchase arriving once by notification and once by shared SMS.
 */
object Deduplicator {
    val WINDOW: Duration = Duration.ofMinutes(2)

    fun isDuplicate(amountCents: Long, sourcePackage: String?, source: ExpenseSource, occurredAt: Instant, recent: List<Expense>): Boolean =
        recent.any { other ->
            other.source != ExpenseSource.MANUAL &&
                other.amountCents == amountCents &&
                Duration.between(other.occurredAt, occurredAt).abs() <= WINDOW &&
                (other.sourcePackage == sourcePackage || other.source != source)
        }
}
