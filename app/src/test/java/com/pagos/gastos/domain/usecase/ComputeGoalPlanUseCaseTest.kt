package com.pagos.gastos.domain.usecase

import com.pagos.gastos.domain.model.ContributionFrequency
import com.pagos.gastos.domain.model.SavingsGoal
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ComputeGoalPlanUseCaseTest {
    private val compute = ComputeGoalPlanUseCase()

    private fun goal(target: Long, current: Long, deadline: LocalDate, frequency: ContributionFrequency) =
        SavingsGoal(1, "Viaje", target, current, LocalDate.of(2026, 1, 1), deadline, frequency)

    @Test
    fun `monthly contribution rounds up`() {
        // Nov and Dec 2026 -> 2 periods; 1.000.001 cents remaining / 2 = 500.000,5 -> 500.001
        val plan = compute(goal(1_000_001, 0, LocalDate.of(2026, 12, 15), ContributionFrequency.MONTHLY), LocalDate.of(2026, 11, 22))
        assertEquals(2, plan.periodsLeft)
        assertEquals(500_001, plan.perPeriodCents)
        assertFalse(plan.isOverdue)
    }

    @Test
    fun `daily counts today and deadline`() {
        val plan = compute(goal(1_000, 0, LocalDate.of(2026, 11, 30), ContributionFrequency.DAILY), LocalDate.of(2026, 11, 22))
        assertEquals(9, plan.periodsLeft)
        assertEquals(112, plan.perPeriodCents) // 1000 / 9 = 111.1 -> 112
    }

    @Test
    fun `weekly crossing end of month uses monday weeks`() {
        // Thu 2026-11-26 (week of Mon 23) .. Wed 2026-12-09 (week of Mon 7): weeks 23, 30, 7 -> 3
        val plan = compute(goal(300_000, 0, LocalDate.of(2026, 12, 9), ContributionFrequency.WEEKLY), LocalDate.of(2026, 11, 26))
        assertEquals(3, plan.periodsLeft)
        assertEquals(100_000, plan.perPeriodCents)
    }

    @Test
    fun `deadline in the past is overdue and asks for the remaining amount`() {
        val plan = compute(goal(500_000, 200_000, LocalDate.of(2026, 10, 1), ContributionFrequency.MONTHLY), LocalDate.of(2026, 11, 22))
        assertTrue(plan.isOverdue)
        assertEquals(0, plan.periodsLeft)
        assertEquals(300_000, plan.perPeriodCents)
    }

    @Test
    fun `goal already met is completed`() {
        val plan = compute(goal(500_000, 600_000, LocalDate.of(2026, 12, 1), ContributionFrequency.WEEKLY), LocalDate.of(2026, 11, 22))
        assertTrue(plan.isCompleted)
        assertEquals(0, plan.perPeriodCents)
        assertEquals(1f, plan.progress)
    }

    @Test
    fun `deadline today is one period`() {
        val today = LocalDate.of(2026, 11, 22)
        assertEquals(1, compute.periodsLeft(today, today, ContributionFrequency.DAILY))
        assertEquals(1, compute.periodsLeft(today, today, ContributionFrequency.WEEKLY))
        assertEquals(1, compute.periodsLeft(today, today, ContributionFrequency.MONTHLY))
    }
}
