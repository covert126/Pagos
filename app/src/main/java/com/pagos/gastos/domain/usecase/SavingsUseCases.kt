package com.pagos.gastos.domain.usecase

import com.pagos.gastos.domain.model.Contribution
import com.pagos.gastos.domain.model.SavingsGoal
import com.pagos.gastos.domain.repository.SavingsRepository
import javax.inject.Inject

class SaveGoalUseCase
@Inject
constructor(private val savings: SavingsRepository) {
    suspend operator fun invoke(goal: SavingsGoal): Long {
        require(goal.targetCents > 0) { "target must be positive" }
        require(!goal.deadline.isBefore(goal.startDate)) { "deadline before start" }
        return savings.upsertGoal(goal)
    }
}

/** Adds a contribution and updates the goal's current amount atomically. */
class AddContributionUseCase
@Inject
constructor(private val savings: SavingsRepository) {
    suspend operator fun invoke(contribution: Contribution) {
        require(contribution.amountCents > 0) { "amount must be positive" }
        savings.addContribution(contribution)
    }
}
