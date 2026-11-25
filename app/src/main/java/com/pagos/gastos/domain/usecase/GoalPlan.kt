package com.pagos.gastos.domain.usecase

import com.pagos.gastos.domain.model.ContributionFrequency
import com.pagos.gastos.domain.model.SavingsGoal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class GoalPlan(
    val remainingCents: Long,
    val periodsLeft: Long,
    /** Contribution needed per period, rounded up. When the deadline passed, the whole remaining amount. */
    val perPeriodCents: Long,
    val progress: Float,
    val isCompleted: Boolean,
    val isOverdue: Boolean
)

/**
 * Contribution per period = (targetCents − currentCents) / periodsLeft(today, deadline, frequency), rounded up.
 * A period counts when it starts (or is in progress) between today and the deadline, inclusive.
 * Weeks start on Monday.
 */
class ComputeGoalPlanUseCase
@Inject
constructor() {
    operator fun invoke(goal: SavingsGoal, today: LocalDate): GoalPlan {
        val remaining = (goal.targetCents - goal.currentCents).coerceAtLeast(0)
        val progress = if (goal.targetCents <= 0) 1f else (goal.currentCents.toFloat() / goal.targetCents).coerceIn(0f, 1f)
        if (remaining == 0L) {
            return GoalPlan(0, 0, 0, progress, isCompleted = true, isOverdue = false)
        }
        val periods = periodsLeft(today, goal.deadline, goal.contributionFrequency)
        if (periods <= 0) {
            return GoalPlan(remaining, 0, remaining, progress, isCompleted = false, isOverdue = true)
        }
        val perPeriod = (remaining + periods - 1) / periods
        return GoalPlan(remaining, periods, perPeriod, progress, isCompleted = false, isOverdue = false)
    }

    fun periodsLeft(today: LocalDate, deadline: LocalDate, frequency: ContributionFrequency): Long {
        if (deadline.isBefore(today)) return 0
        return when (frequency) {
            ContributionFrequency.DAILY -> ChronoUnit.DAYS.between(today, deadline) + 1
            ContributionFrequency.WEEKLY -> ChronoUnit.WEEKS.between(today.weekStart(), deadline.weekStart()) + 1
            ContributionFrequency.MONTHLY -> ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(deadline)) + 1
        }
    }

    private fun LocalDate.weekStart(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
