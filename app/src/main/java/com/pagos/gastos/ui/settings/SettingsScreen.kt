package com.pagos.gastos.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.BuildConfig
import com.pagos.gastos.R
import com.pagos.gastos.capture.FinancialAppDetector
import com.pagos.gastos.domain.repository.DataWiper
import com.pagos.gastos.ui.components.ConfirmDialog
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel
@Inject
constructor(
    private val detector: FinancialAppDetector,
    private val wiper: DataWiper,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    fun isListenerGranted() = detector.isListenerPermissionGranted()

    fun openListenerSettings() = context.startActivity(detector.listenerSettingsIntent())

    fun openBatterySettings() =
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun wipeAll() = viewModelScope.launch { wiper.wipeAll() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenCategories: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSecurity: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    var granted by remember { mutableStateOf(viewModel.isListenerGranted()) }
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    LifecycleResumeEffect(Unit) {
        granted = viewModel.isListenerGranted()
        onPauseOrDispose { }
    }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_settings)) }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SettingsItem(
                stringResource(R.string.notification_access),
                stringResource(if (granted) R.string.notification_access_on else R.string.notification_access_off),
                viewModel::openListenerSettings
            )
            SettingsItem(stringResource(R.string.listened_apps), stringResource(R.string.listened_apps_summary), onOpenApps)
            SettingsItem(stringResource(R.string.battery), stringResource(R.string.battery_summary)) { dialog = SettingsDialog.BATTERY }
            HorizontalDivider()
            SettingsItem(stringResource(R.string.categories), stringResource(R.string.categories_summary), onOpenCategories)
            SettingsItem(stringResource(R.string.budgets), stringResource(R.string.budgets_summary), onOpenBudgets)
            HorizontalDivider()
            SettingsItem(stringResource(R.string.security), stringResource(R.string.security_summary), onOpenSecurity)
            SettingsItem(stringResource(R.string.privacy_policy), stringResource(R.string.privacy_summary)) {
                dialog =
                    SettingsDialog.PRIVACY
            }
            SettingsItem(stringResource(R.string.wipe_data), stringResource(R.string.wipe_data_summary)) { dialog = SettingsDialog.WIPE }
            HorizontalDivider()
            ListItem(headlineContent = { Text(stringResource(R.string.version, BuildConfig.VERSION_NAME)) })
        }
    }
    when (dialog) {
        SettingsDialog.BATTERY ->
            ConfirmDialog(
                title = stringResource(R.string.battery),
                text = stringResource(R.string.battery_explanation),
                confirmLabel = stringResource(R.string.open_settings),
                onConfirm = {
                    dialog = null
                    viewModel.openBatterySettings()
                },
                onDismiss = { dialog = null }
            )
        SettingsDialog.PRIVACY ->
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(R.string.privacy_policy)) },
                text = {
                    Text(
                        stringResource(R.string.privacy_policy_text),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                },
                confirmButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.accept)) } }
            )
        SettingsDialog.WIPE ->
            ConfirmDialog(
                title = stringResource(R.string.wipe_data),
                text = stringResource(R.string.wipe_data_confirm),
                confirmLabel = stringResource(R.string.delete),
                onConfirm = {
                    dialog = null
                    viewModel.wipeAll()
                },
                onDismiss = { dialog = null }
            )
        null -> Unit
    }
}

private enum class SettingsDialog { BATTERY, PRIVACY, WIPE }

@Composable
private fun SettingsItem(title: String, summary: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        modifier = Modifier.clickable(onClick = onClick)
    )
}
