package com.pagos.gastos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.domain.repository.SettingsRepository
import com.pagos.gastos.ui.lock.AppLockManager
import com.pagos.gastos.ui.lock.LockState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class MainUiState(val lock: LockState = LockState.LOADING, val onboardingDone: Boolean? = null, val biometricEnabled: Boolean = false)

@HiltViewModel
class MainViewModel
@Inject
constructor(settings: SettingsRepository, appLock: AppLockManager) : ViewModel() {
    val state: StateFlow<MainUiState> =
        combine(appLock.state, settings.onboardingDone.map<Boolean, Boolean?> { it }, settings.biometricEnabled) { lock, done, bio ->
            MainUiState(lock, done, bio)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    /** Expense to open from a notification ("Más") or widget (0 = new manual expense). */
    private val _pendingExpense = MutableStateFlow<Long?>(null)
    val pendingExpense: StateFlow<Long?> = _pendingExpense

    fun openExpense(id: Long) {
        _pendingExpense.value = id
    }

    fun consumePendingExpense() {
        _pendingExpense.value = null
    }
}
