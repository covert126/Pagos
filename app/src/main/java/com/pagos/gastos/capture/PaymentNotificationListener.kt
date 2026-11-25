package com.pagos.gastos.capture

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.pagos.gastos.BuildConfig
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
            if (!listenedApps.isEnabled(sourcePackage)) {
                debugLog("ignored: $sourcePackage is not an enabled app")
                return@launch
            }
            val extras = notification.extras
            val input =
                NotificationInput(
                    packageName = sourcePackage,
                    title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                    text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
                    bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                    postedAt = Instant.ofEpochMilli(sbn.postTime)
                )
            runCatching { processNotification(input) }
                .onSuccess { outcome ->
                    debugLog("processed from $sourcePackage -> ${outcome::class.simpleName}")
                    notifier.onCapture(outcome)
                }.onFailure { error -> Log.e(TAG, "capture failed for $sourcePackage", error) }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        debugLog("listener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        debugLog("listener disconnected, requesting rebind")
        requestRebind(ComponentName(this, PaymentNotificationListener::class.java))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** Debug builds only. Never logs notification text or amounts (only package + outcome). */
    private fun debugLog(message: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message)
    }

    companion object {
        private const val TAG = "PagosCapture"

        /**
         * Asks Android to (re)connect the listener. After a crash or an update, Android — and MIUI in
         * particular — may keep the permission granted but leave the service unbound, so nothing is
         * captured until the user toggles the permission. Called whenever the app process starts.
         */
        fun ensureBound(context: Context) {
            val granted = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
            if (!granted) return
            runCatching { requestRebind(ComponentName(context, PaymentNotificationListener::class.java)) }
                .onFailure { Log.w(TAG, "requestRebind failed", it) }
        }
    }
}
