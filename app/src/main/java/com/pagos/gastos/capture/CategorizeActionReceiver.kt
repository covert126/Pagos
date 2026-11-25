package com.pagos.gastos.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pagos.gastos.domain.usecase.CategorizeExpenseUseCase
import com.pagos.gastos.domain.usecase.ConfirmPurchaseUseCase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Handles the buttons of our own notifications (category chosen / "¿Fue una compra?" Sí-No). */
@AndroidEntryPoint
class CategorizeActionReceiver : BroadcastReceiver() {
    @Inject lateinit var categorize: CategorizeExpenseUseCase

    @Inject lateinit var confirmPurchase: ConfirmPurchaseUseCase

    @Inject lateinit var notifier: CategorizePromptNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val expenseId = intent.getLongExtra(EXTRA_EXPENSE_ID, -1)
        if (expenseId < 0) return
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    ACTION_CATEGORIZE -> {
                        notifier.cancel(expenseId)
                        val alert = categorize(expenseId, intent.getLongExtra(EXTRA_CATEGORY_ID, -1))
                        alert?.let(notifier::showBudgetAlert)
                    }
                    ACTION_CONFIRM -> {
                        notifier.cancel(expenseId)
                        val updated = confirmPurchase(expenseId, intent.getBooleanExtra(EXTRA_IS_PURCHASE, false))
                        if (updated != null && intent.getBooleanExtra(EXTRA_IS_PURCHASE, false)) notifier.showCategorize(updated)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        const val ACTION_CATEGORIZE = "com.pagos.gastos.action.CATEGORIZE"
        const val ACTION_CONFIRM = "com.pagos.gastos.action.CONFIRM"
        internal const val EXTRA_EXPENSE_ID = "expense_id"
        internal const val EXTRA_CATEGORY_ID = "category_id"
        internal const val EXTRA_IS_PURCHASE = "is_purchase"

        fun categorizeIntent(context: Context, expenseId: Long, categoryId: Long) = Intent(context, CategorizeActionReceiver::class.java)
            .setAction(ACTION_CATEGORIZE)
            .putExtra(EXTRA_EXPENSE_ID, expenseId)
            .putExtra(EXTRA_CATEGORY_ID, categoryId)

        fun confirmIntent(context: Context, expenseId: Long, isPurchase: Boolean) = Intent(context, CategorizeActionReceiver::class.java)
            .setAction(ACTION_CONFIRM)
            .putExtra(EXTRA_EXPENSE_ID, expenseId)
            .putExtra(EXTRA_IS_PURCHASE, isPurchase)
    }
}
