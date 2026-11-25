package com.pagos.gastos.ui.settings

import androidx.biometric.BiometricManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.data.security.PinHasher
import com.pagos.gastos.domain.repository.SettingsRepository
import com.pagos.gastos.ui.components.BackTopBar
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SecurityUiState(val hasPin: Boolean = false, val biometricEnabled: Boolean = false)

const val PIN_LENGTH = 4

@HiltViewModel
class SecurityViewModel
@Inject
constructor(private val settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<SecurityUiState> =
        combine(settings.pinHash, settings.biometricEnabled) { pin, bio -> SecurityUiState(pin != null, bio && pin != null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SecurityUiState())

    fun setPin(pin: String) = viewModelScope.launch {
        val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin) }
        settings.setPinHash(hash)
    }

    fun removePin() = viewModelScope.launch {
        settings.setPinHash(null)
        settings.setBiometricEnabled(false)
    }

    fun setBiometric(enabled: Boolean) = viewModelScope.launch { settings.setBiometricEnabled(enabled) }
}

@Composable
fun SecurityScreen(onBack: () -> Unit, viewModel: SecurityViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showPinDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val biometricAvailable =
        remember {
            BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.security), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ListItem(
                headlineContent = { Text(stringResource(if (state.hasPin) R.string.change_pin else R.string.set_pin)) },
                supportingContent = { Text(stringResource(R.string.pin_summary)) },
                modifier = Modifier.clickable { showPinDialog = true }
            )
            if (state.hasPin) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.remove_pin)) },
                    modifier = Modifier.clickable { viewModel.removePin() }
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.use_biometric)) },
                    supportingContent = {
                        if (!biometricAvailable) Text(stringResource(R.string.biometric_unavailable))
                    },
                    trailingContent = {
                        Switch(
                            checked = state.biometricEnabled,
                            enabled = biometricAvailable,
                            onCheckedChange = viewModel::setBiometric
                        )
                    }
                )
            }
        }
    }
    if (showPinDialog) {
        var first by remember { mutableStateOf("") }
        var second by remember { mutableStateOf("") }
        val valid = first.length >= PIN_LENGTH && first == second
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(stringResource(R.string.set_pin)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PinField(first, { first = it }, stringResource(R.string.pin_new))
                    PinField(second, { second = it }, stringResource(R.string.pin_repeat))
                    if (second.isNotEmpty() && first != second) {
                        Text(stringResource(R.string.pin_mismatch), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = {
                    viewModel.setPin(first)
                    showPinDialog = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
fun PinField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(8)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
    )
}
