package com.pagos.gastos

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pagos.gastos.ui.lock.LockScreen
import com.pagos.gastos.ui.lock.LockState
import com.pagos.gastos.ui.navigation.AppNavHost
import com.pagos.gastos.ui.onboarding.OnboardingScreen
import com.pagos.gastos.ui.theme.GastosTheme
import dagger.hilt.android.AndroidEntryPoint

/** FragmentActivity (not plain ComponentActivity) because BiometricPrompt needs it. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            GastosTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    when {
                        state.lock == LockState.LOADING || state.onboardingDone == null -> Loading()
                        state.lock == LockState.LOCKED -> LockScreen(biometricEnabled = state.biometricEnabled)
                        state.onboardingDone == false -> OnboardingScreen()
                        else -> AppNavHost(viewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val expenseId = intent.getLongExtra(EXTRA_EXPENSE_ID, -1)
        when {
            expenseId > 0 -> viewModel.openExpense(expenseId)
            intent.getBooleanExtra(EXTRA_NEW_EXPENSE, false) -> viewModel.openExpense(0)
        }
        intent.removeExtra(EXTRA_EXPENSE_ID)
        intent.removeExtra(EXTRA_NEW_EXPENSE)
    }

    companion object {
        const val EXTRA_EXPENSE_ID = "extra_expense_id"
        const val EXTRA_NEW_EXPENSE = "extra_new_expense"
    }
}

@androidx.compose.runtime.Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}
