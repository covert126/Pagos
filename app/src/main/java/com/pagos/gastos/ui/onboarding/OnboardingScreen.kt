package com.pagos.gastos.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.capture.FinancialAppDetector
import com.pagos.gastos.domain.repository.SettingsRepository
import com.pagos.gastos.ui.settings.ListenedAppsViewModel
import com.pagos.gastos.ui.settings.appRows
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel
@Inject
constructor(
    private val settings: SettingsRepository,
    private val detector: FinancialAppDetector,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    fun isListenerGranted() = detector.isListenerPermissionGranted()

    fun openListenerSettings() = context.startActivity(detector.listenerSettingsIntent())

    fun openBatterySettings() =
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun finish() = viewModelScope.launch {
        settings.setConsentAccepted(true)
        settings.setOnboardingDone(true)
    }
}

private const val STEPS = 5

/** Explains the notification permission *before* requesting it, collects Habeas Data consent and listened apps. */
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel = hiltViewModel(), appsViewModel: ListenedAppsViewModel = hiltViewModel()) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var consent by rememberSaveable { mutableStateOf(false) }
    var showPolicy by rememberSaveable { mutableStateOf(false) }
    var listenerGranted by rememberSaveable { mutableStateOf(viewModel.isListenerGranted()) }
    LifecycleResumeEffect(Unit) {
        listenerGranted = viewModel.isListenerGranted()
        onPauseOrDispose { }
    }
    val postPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.finish() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp)) {
        LinearProgressIndicator(progress = { (step + 1f) / STEPS }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.padding(8.dp))
        Column(Modifier.weight(1f)) {
            when (step) {
                0 -> TextStep(R.string.onb_welcome_title, R.string.onb_welcome_text)
                1 ->
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        TextStep(R.string.onb_privacy_title, R.string.onb_privacy_text)
                        TextButton(onClick = { showPolicy = !showPolicy }) { Text(stringResource(R.string.privacy_policy)) }
                        if (showPolicy) {
                            Card {
                                Text(
                                    stringResource(R.string.privacy_policy_text),
                                    Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = consent, onCheckedChange = { consent = it })
                            Text(stringResource(R.string.onb_consent), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                2 ->
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextStep(R.string.onb_permission_title, R.string.onb_permission_text)
                        if (listenerGranted) {
                            Text(stringResource(R.string.notification_access_on), color = MaterialTheme.colorScheme.primary)
                        } else {
                            Button(onClick = viewModel::openListenerSettings) { Text(stringResource(R.string.enable_permission)) }
                        }
                    }
                3 -> {
                    val rows by appsViewModel.rows.collectAsStateWithLifecycle()
                    Text(stringResource(R.string.onb_apps_title), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.listened_apps_hint), style = MaterialTheme.typography.bodySmall)
                    LazyColumn { appRows(rows, appsViewModel::toggle) }
                }
                else ->
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextStep(R.string.onb_limits_title, R.string.onb_limits_text)
                        Text(stringResource(R.string.battery_explanation), style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = viewModel::openBatterySettings) { Text(stringResource(R.string.battery)) }
                    }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (step > 0) TextButton(onClick = { step-- }) { Text(stringResource(R.string.back)) } else Spacer(Modifier)
            val canContinue = step != 1 || consent
            Button(enabled = canContinue, onClick = {
                if (step < STEPS - 1) {
                    step++
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    postPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.finish()
                }
            }) { Text(stringResource(if (step < STEPS - 1) R.string.next else R.string.start)) }
        }
    }
}

@Composable
private fun TextStep(title: Int, text: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    }
}
