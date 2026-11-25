package com.pagos.gastos.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.capture.FinancialAppDetector
import com.pagos.gastos.capture.InstalledApp
import com.pagos.gastos.domain.model.ListenedApp
import com.pagos.gastos.domain.repository.ListenedAppRepository
import com.pagos.gastos.ui.components.BackTopBar
import com.pagos.gastos.ui.components.SectionTitle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppRow(val app: InstalledApp, val enabled: Boolean)

@HiltViewModel
class ListenedAppsViewModel
@Inject
constructor(private val repository: ListenedAppRepository, private val detector: FinancialAppDetector) :
    ViewModel() {
    private val installed = MutableStateFlow<List<InstalledApp>>(emptyList())

    val rows: StateFlow<List<AppRow>> =
        combine(installed, repository.observeAll()) { apps, saved ->
            val enabled = saved.filter { it.enabled }.map { it.packageName }.toSet()
            apps.map { AppRow(it, it.packageName in enabled) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) { installed.value = detector.installedApps() }
    }

    fun toggle(app: InstalledApp, enabled: Boolean) =
        viewModelScope.launch { repository.upsert(ListenedApp(app.packageName, app.label, enabled)) }
}

@Composable
fun ListenedAppsScreen(onBack: () -> Unit, viewModel: ListenedAppsViewModel = hiltViewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    Scaffold(topBar = { BackTopBar(stringResource(R.string.listened_apps), onBack) }) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            item {
                Text(
                    stringResource(R.string.listened_apps_hint),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(16.dp)
                )
            }
            appRows(rows, viewModel::toggle)
        }
    }
}

/** Shared with onboarding: suggested financial apps first, then the rest. */
fun LazyListScope.appRows(rows: List<AppRow>, onToggle: (InstalledApp, Boolean) -> Unit) {
    val (suggested, others) = rows.partition { it.app.suggested }
    item { SectionTitle(stringResource(R.string.apps_suggested), Modifier.padding(horizontal = 16.dp)) }
    if (suggested.isEmpty()) {
        item { Text(stringResource(R.string.apps_none_suggested), modifier = Modifier.padding(horizontal = 16.dp)) }
    }
    items(suggested, key = { "s" + it.app.packageName }) { AppSwitchRow(it, onToggle) }
    item { SectionTitle(stringResource(R.string.apps_others), Modifier.padding(horizontal = 16.dp)) }
    items(others, key = { "o" + it.app.packageName }) { AppSwitchRow(it, onToggle) }
}

@Composable
private fun AppSwitchRow(row: AppRow, onToggle: (InstalledApp, Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.app.label)
            Text(row.app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = row.enabled, onCheckedChange = { onToggle(row.app, it) })
    }
}
