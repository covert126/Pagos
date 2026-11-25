package com.pagos.gastos.capture

import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import java.time.Duration
import java.time.Instant

/**
 * Same amount + same currency within 2 minutes from any automatic source → the same purchase.
 *
 * Paying with a wallet usually posts two notifications for one purchase (e.g. Google Wallet *and* the
 * bank app), so the package is deliberately not compared. Manual entries are never treated as
 * duplicates. Trade-off: two real identical purchases within 2 minutes are counted once; the user can
 * add the second one manually.
 */
object Deduplicator {
    val WINDOW: Duration = Duration.ofMinutes(2)

    /** The already stored expense this capture duplicates, or null when it is a new purchase. */
    fun findDuplicate(amountCents: Long, currency: String, occurredAt: Instant, recent: List<Expense>): Expense? = recent
        .filter { other ->
            other.source != ExpenseSource.MANUAL &&
                other.amountCents == amountCents &&
                other.currency == currency &&
                Duration.between(other.occurredAt, occurredAt).abs() <= WINDOW
        }.minByOrNull { Duration.between(it.occurredAt, occurredAt).abs() }

    fun isDuplicate(amountCents: Long, currency: String, occurredAt: Instant, recent: List<Expense>): Boolean =
        findDuplicate(amountCents, currency, occurredAt, recent) != null
}
