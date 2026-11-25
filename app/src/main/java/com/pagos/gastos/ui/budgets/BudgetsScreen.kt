package com.pagos.gastos.ui.budgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.domain.model.Budget
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.DEFAULT_CURRENCY
import com.pagos.gastos.domain.repository.BudgetRepository
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.usecase.countsAsSpending
import com.pagos.gastos.ui.components.BackTopBar
import com.pagos.gastos.ui.components.CategoryDot
import com.pagos.gastos.ui.components.MoneyField
import com.pagos.gastos.util.MoneyFormatter
import com.pagos.gastos.util.TimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BudgetRow(val category: Category, val budget: Budget?, val spentCents: Long)

/** Fase 1.1: presupuestos por categoría (alertas al 80 % y 100 % en CheckBudgetUseCase). */
@HiltViewModel
class BudgetsViewModel
@Inject
constructor(
    categories: CategoryRepository,
    expenses: ExpenseRepository,
    private val budgets: BudgetRepository,
    time: TimeProvider
) : ViewModel() {
    private val month = YearMonth.from(time.today())
    private val from = month.atDay(1).atStartOfDay(time.zone()).toInstant()
    private val to = month.plusMonths(1).atDay(1).atStartOfDay(time.zone()).toInstant()

    val rows: StateFlow<List<BudgetRow>> =
        combine(categories.observeActive(), budgets.observeForMonth(month), expenses.observeBetween(from, to)) {
                cats,
                list,
                monthExpenses
            ->
            val spent =
                monthExpenses
                    .filter { it.countsAsSpending() && it.currency == DEFAULT_CURRENCY }
                    .groupBy { it.categoryId }
                    .mapValues { (_, l) -> l.sumOf { it.amountCents } }
            cats.map { c -> BudgetRow(c, list.firstOrNull { it.categoryId == c.id }, spent[c.id] ?: 0) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setLimit(categoryId: Long, limitCents: Long?) = viewModelScope.launch {
        val existing = budgets.getForCategory(categoryId, month)
        if (limitCents == null || limitCents <= 0) {
            existing?.let { budgets.delete(it.id) }
        } else {
            budgets.upsert(Budget(existing?.id ?: 0, categoryId, limitCents, month))
        }
    }
}

@Composable
fun BudgetsScreen(onBack: () -> Unit, viewModel: BudgetsViewModel = hiltViewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<BudgetRow?>(null) }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.budgets), onBack) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                Text(
                    stringResource(R.string.budgets_hint),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(16.dp)
                )
            }
            items(rows, key = { it.category.id }) { row ->
                Row(
                    Modifier.fillMaxWidth().clickable { editing = row }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryDot(row.category)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(row.category.name)
                        val limit = row.budget?.limitCents
                        if (limit == null) {
                            Text(stringResource(R.string.budget_none), style = MaterialTheme.typography.bodySmall)
                        } else {
                            val fraction = (row.spentCents.toFloat() / limit).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = if (row.spentCents >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            )
                            Text(
                                "${MoneyFormatter.format(row.spentCents)} / ${MoneyFormatter.format(limit)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
    editing?.let { row ->
        var text by remember(row) { mutableStateOf(row.budget?.let { (it.limitCents / 100).toString() }.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(R.string.budget_for, row.category.name)) },
            text = { MoneyField(text, { text = it }, stringResource(R.string.budget_limit)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setLimit(row.category.id, MoneyFormatter.parseInput(text))
                    editing = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
