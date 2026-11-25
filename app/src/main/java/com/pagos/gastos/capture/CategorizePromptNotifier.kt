package com.pagos.gastos.capture

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pagos.gastos.MainActivity
import com.pagos.gastos.R
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.usecase.BudgetAlert
import com.pagos.gastos.domain.usecase.CaptureOutcome
import com.pagos.gastos.domain.usecase.SuggestCategoriesUseCase
import com.pagos.gastos.util.MoneyFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Our own notifications: "categorize this expense" (top 3 categories as buttons, tap = more),
 * "¿Fue una compra de $X?" (Sí / No), budget alerts and savings reminders.
 */
@Singleton
class CategorizePromptNotifier
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val suggestCategories: SuggestCategoriesUseCase
) {
    private val manager get() = NotificationManagerCompat.from(context)

    fun createChannels() {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(
                    CHANNEL_CAPTURE,
                    context.getString(R.string.channel_capture),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = context.getString(R.string.channel_capture_desc) },
                NotificationChannel(
                    CHANNEL_ALERTS,
                    context.getString(R.string.channel_alerts),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        )
    }

    suspend fun onCapture(outcome: CaptureOutcome) {
        when (outcome) {
            is CaptureOutcome.NeedsCategory -> showCategorize(outcome.expense)
            is CaptureOutcome.NeedsConfirmation -> showConfirm(outcome.expense)
            CaptureOutcome.Duplicate, CaptureOutcome.Ignored -> Unit
        }
    }

    suspend fun showCategorize(expense: Expense) {
        val amount = MoneyFormatter.format(expense.amountCents, expense.currency)
        val title =
            expense.merchant?.let { context.getString(R.string.notif_categorize_title_merchant, amount, it) }
                ?: context.getString(R.string.notif_categorize_title, amount)
        val builder =
            base(expense.id)
                .setContentTitle(title)
                .setContentText(context.getString(R.string.notif_categorize_text))
        // Android shows at most 3 action buttons: top 3 categories; tapping the notification = "Más".
        suggestCategories(expense.merchant, limit = 3).forEachIndexed { index, category ->
            val intent =
                CategorizeActionReceiver.categorizeIntent(context, expense.id, category.id)
            builder.addAction(0, "${category.icon} ${category.name}", broadcast(intent, expense.id, index))
        }
        notify(expense.id, builder)
    }

    private fun showConfirm(expense: Expense) {
        val amount = MoneyFormatter.format(expense.amountCents, expense.currency)
        val builder =
            base(expense.id)
                .setContentTitle(context.getString(R.string.notif_confirm_title, amount))
                .setContentText(expense.merchant ?: context.getString(R.string.notif_confirm_text))
                .addAction(
                    0,
                    context.getString(R.string.yes),
                    broadcast(CategorizeActionReceiver.confirmIntent(context, expense.id, true), expense.id, 5)
                ).addAction(
                    0,
                    context.getString(R.string.no),
                    broadcast(CategorizeActionReceiver.confirmIntent(context, expense.id, false), expense.id, 6)
                )
        notify(expense.id, builder)
    }

    fun showBudgetAlert(alert: BudgetAlert) {
        val text =
            context.getString(
                if (alert.percent >= 100) R.string.notif_budget_exceeded else R.string.notif_budget_warning,
                alert.categoryName,
                MoneyFormatter.format(alert.spentCents),
                MoneyFormatter.format(alert.limitCents)
            )
        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_wallet)
                .setContentTitle(context.getString(R.string.notif_budget_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(openApp(null, BUDGET_NOTIFICATION_ID))
                .setAutoCancel(true)
        post(BUDGET_NOTIFICATION_ID + alert.categoryName.hashCode() % 1000, builder)
    }

    fun showSavingsReminder(text: String) {
        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_wallet)
                .setContentTitle(context.getString(R.string.notif_savings_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(openApp(null, SAVINGS_NOTIFICATION_ID))
                .setAutoCancel(true)
        post(SAVINGS_NOTIFICATION_ID, builder)
    }

    fun cancel(expenseId: Long) = manager.cancel(notificationId(expenseId))

    private fun base(expenseId: Long) = NotificationCompat
        .Builder(context, CHANNEL_CAPTURE)
        .setSmallIcon(R.drawable.ic_stat_wallet)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setContentIntent(openApp(expenseId, notificationId(expenseId)))
        .setAutoCancel(true)

    private fun openApp(expenseId: Long?, requestCode: Int): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                expenseId?.let { putExtra(MainActivity.EXTRA_EXPENSE_ID, it) }
            }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun broadcast(intent: Intent, expenseId: Long, index: Int) = PendingIntent.getBroadcast(
        context,
        notificationId(expenseId) * 10 + index,
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun notify(expenseId: Long, builder: NotificationCompat.Builder) = post(notificationId(expenseId), builder)

    private fun post(id: Int, builder: NotificationCompat.Builder) {
        val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
                android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU
        if (granted && manager.areNotificationsEnabled()) {
            @Suppress("MissingPermission")
            manager.notify(id, builder.build())
        }
    }

    private fun notificationId(expenseId: Long) = (expenseId % MAX_ID).toInt() + 1000

    companion object {
        const val CHANNEL_CAPTURE = "capture"
        const val CHANNEL_ALERTS = "alerts"
        private const val BUDGET_NOTIFICATION_ID = 10
        private const val SAVINGS_NOTIFICATION_ID = 20
        private const val MAX_ID = 10_000_000L
    }
}
