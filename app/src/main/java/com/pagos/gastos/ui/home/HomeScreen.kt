package com.pagos.gastos.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pagos.gastos.R
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.ui.components.CategoryDot
import com.pagos.gastos.ui.components.DateTimeFormatterShort
import com.pagos.gastos.ui.components.SectionTitle
import com.pagos.gastos.util.MoneyFormatter
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onAddExpense: () -> Unit,
    onOpenExpense: (Long) -> Unit,
    onOpenListenedApps: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermission()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        viewModel.events.collect { alert ->
            val res = if (alert.percent >= 100) R.string.notif_budget_exceeded else R.string.notif_budget_warning
            snackbar.showSnackbar(
                context.getString(
                    res,
                    alert.categoryName,
                    MoneyFormatter.format(alert.spentCents),
                    MoneyFormatter.format(alert.limitCents)
                )
            )
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddExpense,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_expense)) }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.listenerGranted || !state.hasEnabledApps) {
                item { CaptureWarningCard(state.listenerGranted, onOpenListenedApps, viewModel::openListenerSettings) }
            }
            item { MonthSummaryCard(state) }
            if (state.pendingConfirmation.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.home_to_confirm)) }
                items(state.pendingConfirmation, key = { "c${it.id}" }) { expense ->
                    ConfirmCard(expense, onAnswer = { viewModel.confirm(expense.id, it) })
                }
            }
            item { SectionTitle(stringResource(R.string.home_pending, state.pendingCategory.size)) }
            if (state.pendingCategory.isEmpty()) {
                item { Text(stringResource(R.string.home_no_pending), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(state.pendingCategory, key = { "p${it.id}" }) { expense ->
                PendingCard(
                    expense = expense,
                    categories = state.categories,
                    onCategorize = { viewModel.categorize(expense.id, it) },
                    onDiscard = { viewModel.discard(expense.id) },
                    onOpen = { onOpenExpense(expense.id) }
                )
            }
            if (state.topCategories.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.home_top_categories)) }
                items(state.topCategories, key = { "t${it.first.id}" }) { (category, total) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CategoryDot(category)
                        Spacer(Modifier.width(12.dp))
                        Text(category.name, modifier = Modifier.weight(1f))
                        Text(MoneyFormatter.format(total), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptureWarningCard(listenerGranted: Boolean, onOpenApps: () -> Unit, onOpenPermission: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_capture_off_title), style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.padding(4.dp))
            Text(
                stringResource(if (listenerGranted) R.string.home_no_apps_text else R.string.home_capture_off_text),
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.padding(4.dp))
            Button(onClick = if (listenerGranted) onOpenApps else onOpenPermission) {
                Text(stringResource(if (listenerGranted) R.string.choose_apps else R.string.enable_permission))
            }
        }
    }
}

@Composable
private fun MonthSummaryCard(state: HomeUiState) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.home_month_spent), style = MaterialTheme.typography.labelLarge)
            Text(
                MoneyFormatter.format(state.monthTotalCents),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )
            if (state.previousMonthTotalCents > 0) {
                val diff = state.monthTotalCents - state.previousMonthTotalCents
                val pct = diff * 100 / state.previousMonthTotalCents
                Text(
                    stringResource(
                        if (diff >= 0) R.string.home_vs_last_month_up else R.string.home_vs_last_month_down,
                        kotlin.math.abs(pct)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ConfirmCard(expense: Expense, onAnswer: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.notif_confirm_title, MoneyFormatter.format(expense.amountCents, expense.currency)),
                style = MaterialTheme.typography.titleSmall
            )
            expense.merchant?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = { onAnswer(true) }) { Text(stringResource(R.string.yes)) }
                OutlinedButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.no)) }
            }
        }
    }
}

@Composable
private fun PendingCard(
    expense: Expense,
    categories: List<Category>,
    onCategorize: (Long) -> Unit,
    onDiscard: () -> Unit,
    onOpen: () -> Unit
) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        MoneyFormatter.format(expense.amountCents, expense.currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        listOfNotNull(
                            expense.merchant,
                            expense.occurredAt.atZone(ZoneId.systemDefault()).format(DateTimeFormatterShort)
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDiscard) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.discard))
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                items(categories, key = { it.id }) { category ->
                    AssistChip(onClick = { onCategorize(category.id) }, label = { Text("${category.icon} ${category.name}") })
                }
            }
        }
    }
}
