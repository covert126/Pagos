package com.pagos.gastos.capture

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.pagos.gastos.capture.parser.NotificationInput
import com.pagos.gastos.domain.repository.ListenedAppRepository
import com.pagos.gastos.domain.usecase.ProcessNotificationUseCase
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Reads purchase notifications posted by the banking/wallet apps the user enabled.
 * Thin by design: gating + text extraction only; the rest is delegated to use cases.
 * Never logs notification text or amounts.
 */
@AndroidEntryPoint
class PaymentNotificationListener : NotificationListenerService() {
    @Inject lateinit var listenedApps: ListenedAppRepository

    @Inject lateinit var processNotification: ProcessNotificationUseCase

    @Inject lateinit var notifier: CategorizePromptNotifier

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val sourcePackage = sbn.packageName
        if (sourcePackage == packageName) return
        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        scope.launch {
            // Ignore apps the user did not enable *before* reading any text.
            if (!listenedApps.isEnabled(sourcePackage)) return@launch
            val extras = notification.extras
            val input =
                NotificationInput(
                    packageName = sourcePackage,
                    title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                    text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
                    bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                    postedAt = Instant.ofEpochMilli(sbn.postTime)
                )
            notifier.onCapture(processNotification(input))
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        requestRebind(ComponentName(this, PaymentNotificationListener::class.java))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
