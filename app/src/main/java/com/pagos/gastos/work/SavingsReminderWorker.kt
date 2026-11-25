package com.pagos.gastos.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pagos.gastos.R
import com.pagos.gastos.capture.CategorizePromptNotifier
import com.pagos.gastos.domain.model.ContributionFrequency
import com.pagos.gastos.domain.repository.SavingsRepository
import com.pagos.gastos.domain.usecase.ComputeGoalPlanUseCase
import com.pagos.gastos.util.MoneyFormatter
import com.pagos.gastos.util.TimeProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.DayOfWeek
import java.util.concurrent.TimeUnit

/** Daily check: reminds the contribution due today for each active savings goal. */
@HiltWorker
class SavingsReminderWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val savings: SavingsRepository,
    private val computePlan: ComputeGoalPlanUseCase,
    private val notifier: CategorizePromptNotifier,
    private val time: TimeProvider
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val today = time.today()
        val lines =
            savings.getGoals().mapNotNull { goal ->
                val plan = computePlan(goal, today)
                val due =
                    when (goal.contributionFrequency) {
                        ContributionFrequency.DAILY -> true
                        ContributionFrequency.WEEKLY -> today.dayOfWeek == DayOfWeek.MONDAY
                        ContributionFrequency.MONTHLY -> today.dayOfMonth == 1
                    }
                if (plan.isCompleted || plan.isOverdue || !due) return@mapNotNull null
                applicationContext.getString(R.string.savings_reminder_line, MoneyFormatter.format(plan.perPeriodCents), goal.name)
            }
        if (lines.isNotEmpty()) notifier.showSavingsReminder(lines.joinToString("\n"))
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "savings_reminder"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SavingsReminderWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
