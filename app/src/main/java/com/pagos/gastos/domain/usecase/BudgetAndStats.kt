package com.pagos.gastos.domain.usecase

import com.pagos.gastos.domain.model.DEFAULT_CURRENCY
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.repository.BudgetRepository
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.util.TimeProvider
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/** Expenses that count as real spending (not discarded, not waiting for confirmation). */
fun Expense.countsAsSpending(): Boolean = status == ExpenseStatus.CATEGORIZED || status == ExpenseStatus.PENDING_CATEGORY

data class BudgetAlert(val categoryName: String, val percent: Int, val spentCents: Long, val limitCents: Long)

/** True when spending moved from below to at/above [percent]% of [limitCents]. */
fun budgetThresholdCrossed(beforeCents: Long, afterCents: Long, limitCents: Long, percent: Int): Boolean =
    beforeCents * 100 < limitCents * percent && afterCents * 100 >= limitCents * percent

/** Budget alerts at 80 % and 100 % of the month limit. */
class CheckBudgetUseCase
@Inject
constructor(
    private val budgets: BudgetRepository,
    private val expenses: ExpenseRepository,
    private val categories: CategoryRepository,
    private val time: TimeProvider
) {
    suspend operator fun invoke(categoryId: Long, at: Instant, addedCents: Long): BudgetAlert? {
        val zone = time.zone()
        val month = YearMonth.from(at.atZone(zone))
        val budget = budgets.getForCategory(categoryId, month) ?: return null
        val from = month.atDay(1).atStartOfDay(zone).toInstant()
        val to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant()
        val spent =
            expenses
                .findBetween(from, to)
                .filter { it.categoryId == categoryId && it.countsAsSpending() && it.currency == DEFAULT_CURRENCY }
                .sumOf { it.amountCents }
        val before = spent - addedCents
        val percent =
            listOf(100, 80).firstOrNull { budgetThresholdCrossed(before, spent, budget.limitCents, it) } ?: return null
        val name = categories.getById(categoryId)?.name.orEmpty()
        return BudgetAlert(name, percent, spent, budget.limitCents)
    }
}

enum class StatsPeriod { DAY, WEEK, MONTH }

data class SpendingBucket(val start: LocalDate, val totalCents: Long)

data class CategoryTotal(val categoryId: Long?, val totalCents: Long)

data class SpendingStats(
    val period: StatsPeriod,
    val buckets: List<SpendingBucket>,
    val currentTotalCents: Long,
    val previousTotalCents: Long,
    val byCategory: List<CategoryTotal>,
    val otherCurrencyCount: Int
)

/**
 * Aggregates spending for charts: last 14 days, last 8 weeks (Monday start) or last 6 months,
 * plus the category distribution of the current day / week / month. Only the default currency is summed.
 */
class ComputeSpendingStatsUseCase
@Inject
constructor() {
    operator fun invoke(expenses: List<Expense>, period: StatsPeriod, today: LocalDate, zone: ZoneId): SpendingStats {
        val spending = expenses.filter { it.countsAsSpending() }
        val local = spending.filter { it.currency == DEFAULT_CURRENCY }
        val currentStart = bucketStart(today, period)
        val starts = (bucketCount(period) - 1 downTo 0).map { shift(currentStart, period, -it.toLong()) }
        val byBucket = local.groupBy { bucketStart(it.occurredAt.atZone(zone).toLocalDate(), period) }
        val buckets = starts.map { start -> SpendingBucket(start, byBucket[start].orEmpty().sumOf { it.amountCents }) }
        val current = byBucket[currentStart].orEmpty()
        val previous = byBucket[shift(currentStart, period, -1)].orEmpty()
        val byCategory =
            current
                .groupBy { it.categoryId }
                .map { (id, list) -> CategoryTotal(id, list.sumOf { it.amountCents }) }
                .sortedByDescending { it.totalCents }
        return SpendingStats(
            period = period,
            buckets = buckets,
            currentTotalCents = current.sumOf { it.amountCents },
            previousTotalCents = previous.sumOf { it.amountCents },
            byCategory = byCategory,
            otherCurrencyCount = spending.size - local.size
        )
    }

    private fun bucketCount(period: StatsPeriod) = when (period) {
        StatsPeriod.DAY -> DAY_BUCKETS
        StatsPeriod.WEEK -> WEEK_BUCKETS
        StatsPeriod.MONTH -> MONTH_BUCKETS
    }

    private companion object {
        // How many periods each chart shows (current one included).
        const val DAY_BUCKETS = 14
        const val WEEK_BUCKETS = 8
        const val MONTH_BUCKETS = 6
    }

    private fun bucketStart(date: LocalDate, period: StatsPeriod): LocalDate = when (period) {
        StatsPeriod.DAY -> date
        StatsPeriod.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        StatsPeriod.MONTH -> date.withDayOfMonth(1)
    }

    private fun shift(start: LocalDate, period: StatsPeriod, amount: Long): LocalDate = when (period) {
        StatsPeriod.DAY -> start.plusDays(amount)
        StatsPeriod.WEEK -> start.plusWeeks(amount)
        StatsPeriod.MONTH -> start.plusMonths(amount)
    }
}
