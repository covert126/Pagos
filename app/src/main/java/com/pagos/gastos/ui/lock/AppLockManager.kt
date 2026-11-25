package com.pagos.gastos.ui.lock

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.pagos.gastos.data.security.PinHasher
import com.pagos.gastos.domain.repository.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LockState { LOADING, LOCKED, UNLOCKED }

/** Locks the app at start and whenever it goes to background, if a PIN is configured. */
@Singleton
class AppLockManager
@Inject
constructor(private val settings: SettingsRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(LockState.LOADING)
    val state: StateFlow<LockState> = _state

    fun start() {
        scope.launch { _state.value = if (settings.pinHash.first() != null) LockState.LOCKED else LockState.UNLOCKED }
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    scope.launch { if (settings.pinHash.first() != null) _state.value = LockState.LOCKED }
                }
            }
        )
    }

    suspend fun unlockWithPin(pin: String): Boolean {
        val hash = settings.pinHash.first() ?: return true.also { _state.value = LockState.UNLOCKED }
        val ok = withContext(Dispatchers.Default) { PinHasher.verify(pin, hash) }
        if (ok) _state.value = LockState.UNLOCKED
        return ok
    }

    fun unlockWithBiometric() {
        _state.value = LockState.UNLOCKED
    }

    fun unlockedAfterSetupChange() {
        _state.value = LockState.UNLOCKED
    }
}
