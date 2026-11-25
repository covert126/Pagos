package com.pagos.gastos.ui.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.pagos.gastos.R
import com.pagos.gastos.ui.settings.PIN_LENGTH
import com.pagos.gastos.ui.settings.PinField
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class LockViewModel
@Inject
constructor(val lockManager: AppLockManager) : ViewModel()

@Composable
fun LockScreen(biometricEnabled: Boolean, viewModel: LockViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val activity = context as? FragmentActivity
    val canUseBiometric =
        biometricEnabled &&
            activity != null &&
            BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    val title = stringResource(R.string.unlock_title)
    val usePin = stringResource(R.string.use_pin)

    fun showBiometric() {
        if (activity == null) return
        val prompt =
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(context),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        viewModel.lockManager.unlockWithBiometric()
                    }
                }
            )
        prompt.authenticate(
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(title)
                .setNegativeButtonText(usePin)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build()
        )
    }

    LaunchedEffect(canUseBiometric) { if (canUseBiometric) showBiometric() }

    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Lock, contentDescription = null)
        Text(title, style = MaterialTheme.typography.headlineSmall)
        PinField(pin, {
            pin = it
            error = false
        }, stringResource(R.string.pin))
        if (error) Text(stringResource(R.string.pin_wrong), color = MaterialTheme.colorScheme.error)
        Button(enabled = pin.length >= PIN_LENGTH, onClick = {
            scope.launch {
                error = !viewModel.lockManager.unlockWithPin(pin)
                if (error) pin = ""
            }
        }) { Text(stringResource(R.string.unlock)) }
        if (canUseBiometric) {
            OutlinedButton(onClick = { showBiometric() }) { Text(stringResource(R.string.use_biometric)) }
        }
    }
}
