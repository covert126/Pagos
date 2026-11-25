package com.pagos.gastos.capture

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.pagos.gastos.BuildConfig
import com.pagos.gastos.capture.parser.BankTemplateParser
import com.pagos.gastos.capture.parser.TextNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class InstalledApp(val packageName: String, val label: String, val suggested: Boolean)

/**
 * Suggests banking/wallet apps among the launchable apps (visible through a `<queries>` launcher intent,
 * no QUERY_ALL_PACKAGES): packages with a bank template + name heuristics. The user always confirms.
 */
@Singleton
class FinancialAppDetector
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val templates: BankTemplateParser
) {
    fun installedApps(): List<InstalledApp> {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps =
            pm
                .queryIntentActivities(launcher, PackageManager.MATCH_ALL)
                .map { it.activityInfo.applicationInfo }
                .distinctBy { it.packageName }
                .filter { it.packageName != context.packageName }
                .map { info ->
                    val label = pm.getApplicationLabel(info).toString()
                    InstalledApp(info.packageName, label, isFinancial(info.packageName, label))
                }.toMutableList()
        if (BuildConfig.DEBUG) {
            // Debug only: allows testing with `adb shell cmd notification post ...`.
            apps += InstalledApp(SHELL_PACKAGE, "ADB shell (debug)", suggested = false)
        }
        return apps.sortedWith(compareByDescending<InstalledApp> { it.suggested }.thenBy { it.label.lowercase() })
    }

    fun isFinancial(packageName: String, label: String): Boolean {
        if (packageName in templates.knownPackages) return true
        val haystack = TextNormalizer.normalize("$packageName $label")
        return KEYWORDS.any { haystack.contains(it) }
    }

    fun isListenerPermissionGranted(): Boolean = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun listenerSettingsIntent() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    companion object {
        const val SHELL_PACKAGE = "com.android.shell"

        // Name heuristics (brand and generic words), not package names.
        private val KEYWORDS =
            listOf(
                "banco", "bank", "banc", "bbva", "davivienda", "bancolombia", "nequi", "daviplata", "bogota",
                "occidente", "popular", "av villas", "avvillas", "colpatria", "scotiabank", "itau", "falabella",
                "nubank", ".nu.", "lulo", "movii", "dale", "rappipay", "rappi pay", "wallet", "billetera", "pay",
                "pago", "tarjeta", "card", "credit", "credito", "financ", "fintech", "cooperativa", "coopcentral"
            )
    }
}
