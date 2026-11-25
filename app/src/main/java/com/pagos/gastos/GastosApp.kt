package com.pagos.gastos

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.pagos.gastos.capture.CategorizePromptNotifier
import com.pagos.gastos.capture.PaymentNotificationListener
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.ui.lock.AppLockManager
import com.pagos.gastos.work.SavingsReminderWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class GastosApp :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var notifier: CategorizePromptNotifier

    @Inject lateinit var categories: CategoryRepository

    @Inject lateinit var appLock: AppLockManager

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        PaymentNotificationListener.ensureBound(this)
        appLock.start()
        appScope.launch { categories.ensureDefaults() }
        SavingsReminderWorker.schedule(this)
    }
}
