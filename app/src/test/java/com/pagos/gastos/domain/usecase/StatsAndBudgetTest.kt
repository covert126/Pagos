package com.pagos.gastos.domain.usecase

import com.pagos.gastos.capture.Deduplicator
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import com.pagos.gastos.domain.model.ExpenseStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StatsAndBudgetTest {
    private val zone = ZoneId.of("America/Bogota")

    private fun expense(
        cents: Long,
        at: LocalDateTime,
        category: Long? = 1,
        status: ExpenseStatus = ExpenseStatus.CATEGORIZED,
        currency: String = "COP",
        pkg: String? = "com.bank",
        source: ExpenseSource = ExpenseSource.NOTIFICATION
    ) = Expense(
        amountCents = cents,
        currency = currency,
        occurredAt = at.atZone(zone).toInstant(),
        source = source,
        sourcePackage = pkg,
        status = status,
        categoryId = category
    )

    @Test
    fun `weekly buckets start on monday and exclude discarded and other currencies`() {
        val today = LocalDate.of(2026, 11, 22) // Sunday
        val expenses =
            listOf(
                expense(1_000, LocalDateTime.of(2026, 11, 16, 0, 5)), // Monday, this week
                expense(2_000, LocalDateTime.of(2026, 11, 22, 23, 0), category = 2), // Sunday, this week
                expense(4_000, LocalDateTime.of(2026, 11, 15, 12, 0)), // Sunday, last week
                expense(9_999, LocalDateTime.of(2026, 11, 20, 12, 0), status = ExpenseStatus.DISCARDED),
                expense(9_999, LocalDateTime.of(2026, 11, 20, 12, 0), status = ExpenseStatus.PENDING_CONFIRMATION),
                expense(500, LocalDateTime.of(2026, 11, 20, 12, 0), currency = "USD")
            )
        val stats = ComputeSpendingStatsUseCase()(expenses, StatsPeriod.WEEK, today, zone)
        assertEquals(8, stats.buckets.size)
        assertEquals(LocalDate.of(2026, 11, 16), stats.buckets.last().start)
        assertEquals(3_000, stats.currentTotalCents)
        assertEquals(4_000, stats.previousTotalCents)
        assertEquals(1, stats.otherCurrencyCount)
        assertEquals(listOf(2L, 1L), stats.byCategory.map { it.categoryId })
    }

    @Test
    fun `monthly buckets`() {
        val stats =
            ComputeSpendingStatsUseCase()(
                listOf(expense(1_000, LocalDateTime.of(2026, 6, 30, 23, 59))),
                StatsPeriod.MONTH,
                LocalDate.of(2026, 11, 22),
                zone
            )
        assertEquals(LocalDate.of(2026, 6, 1), stats.buckets.first().start)
        assertEquals(1_000, stats.buckets.first().totalCents)
    }

    @Test
    fun `budget thresholds at 80 and 100 percent`() {
        assertTrue(budgetThresholdCrossed(beforeCents = 70, afterCents = 80, limitCents = 100, percent = 80))
        assertFalse(budgetThresholdCrossed(beforeCents = 80, afterCents = 90, limitCents = 100, percent = 80))
        assertTrue(budgetThresholdCrossed(beforeCents = 90, afterCents = 120, limitCents = 100, percent = 100))
        assertFalse(budgetThresholdCrossed(beforeCents = 10, afterCents = 20, limitCents = 100, percent = 80))
    }

    @Test
    fun `deduplicator - same amount and package within 2 minutes`() {
        val base = LocalDateTime.of(2026, 11, 22, 10, 0)
        val existing = listOf(expense(2_500_000, base))
        val t = { m: Long -> base.plusSeconds(m).atZone(zone).toInstant() }
        assertTrue(Deduplicator.isDuplicate(2_500_000, "com.bank", ExpenseSource.NOTIFICATION, t(90), existing))
        assertFalse(Deduplicator.isDuplicate(2_500_000, "com.bank", ExpenseSource.NOTIFICATION, t(180), existing))
        assertFalse(Deduplicator.isDuplicate(2_400_000, "com.bank", ExpenseSource.NOTIFICATION, t(10), existing))
        assertFalse(Deduplicator.isDuplicate(2_500_000, "com.other", ExpenseSource.NOTIFICATION, t(10), existing))
        // Same purchase arriving as a shared SMS
        assertTrue(Deduplicator.isDuplicate(2_500_000, null, ExpenseSource.SMS, t(30), existing))
        // Manual expenses never count as duplicates
        val manual = listOf(expense(2_500_000, base, pkg = null, source = ExpenseSource.MANUAL))
        assertFalse(Deduplicator.isDuplicate(2_500_000, "com.bank", ExpenseSource.NOTIFICATION, t(10), manual))
    }
}
