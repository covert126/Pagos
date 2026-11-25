package com.pagos.gastos.ui.expenses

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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.capture.parser.TextNormalizer
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.ui.components.CategoryDot
import com.pagos.gastos.ui.components.DateTimeFormatterShort
import com.pagos.gastos.ui.components.EmptyState
import com.pagos.gastos.util.MoneyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class StatusFilter(val label: Int) {
    ALL(R.string.filter_all),
    PENDING(R.string.filter_pending),
    CATEGORIZED(R.string.filter_categorized),
    DISCARDED(R.string.filter_discarded)
}

data class ExpenseListUiState(
    val query: String = "",
    val status: StatusFilter = StatusFilter.ALL,
    val categoryId: Long? = null,
    val categories: List<Category> = emptyList(),
    val expenses: List<Expense> = emptyList()
)

@HiltViewModel
class ExpenseListViewModel
@Inject
constructor(expenses: ExpenseRepository, categories: CategoryRepository) : ViewModel() {
    private val filters = MutableStateFlow(ExpenseListUiState())

    val state: StateFlow<ExpenseListUiState> =
        combine(expenses.observeAll(), categories.observeAll(), filters) { all, cats, f ->
            val q = TextNormalizer.normalize(f.query)
            f.copy(
                categories = cats,
                expenses =
                all.filter { e ->
                    val statusOk =
                        when (f.status) {
                            StatusFilter.ALL -> e.status != ExpenseStatus.DISCARDED
                            StatusFilter.PENDING ->
                                e.status == ExpenseStatus.PENDING_CATEGORY || e.status == ExpenseStatus.PENDING_CONFIRMATION
                            StatusFilter.CATEGORIZED -> e.status == ExpenseStatus.CATEGORIZED
                            StatusFilter.DISCARDED -> e.status == ExpenseStatus.DISCARDED
                        }
                    val categoryOk = f.categoryId == null || e.categoryId == f.categoryId
                    val queryOk =
                        q.isEmpty() ||
                            TextNormalizer.normalize("${e.merchant.orEmpty()} ${e.note.orEmpty()}").contains(q) ||
                            (e.amountCents / 100).toString().contains(q.filter { it.isDigit() }.ifEmpty { "\u0000" })
                    statusOk && categoryOk && queryOk
                }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExpenseListUiState())

    fun setQuery(query: String) = filters.value.let { filters.value = it.copy(query = query) }

    fun setStatus(status: StatusFilter) = filters.value.let { filters.value = it.copy(status = status) }

    fun setCategory(id: Long?) = filters.value.let { filters.value = it.copy(categoryId = if (it.categoryId == id) null else id) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseListScreen(onAddExpense: () -> Unit, onOpenExpense: (Long) -> Unit, viewModel: ExpenseListViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val categoriesById = state.categories.associateBy { it.id }
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_expenses)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddExpense) { Icon(Icons.Default.Add, stringResource(R.string.add_expense)) }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                items(StatusFilter.entries) { filter ->
                    FilterChip(
                        selected = state.status == filter,
                        onClick = { viewModel.setStatus(filter) },
                        label = { Text(stringResource(filter.label)) }
                    )
                }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp)
            ) {
                items(state.categories.filter { it.isActive }, key = { it.id }) { category ->
                    FilterChip(
                        selected = state.categoryId == category.id,
                        onClick = { viewModel.setCategory(category.id) },
                        label = { Text("${category.icon} ${category.name}") }
                    )
                }
            }
            if (state.expenses.isEmpty()) {
                EmptyState(stringResource(R.string.expenses_empty))
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                items(state.expenses, key = { it.id }) { expense ->
                    ExpenseRow(expense, categoriesById[expense.categoryId], onClick = { onOpenExpense(expense.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun ExpenseRow(expense: Expense, category: Category?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryDot(category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                expense.merchant ?: category?.name ?: stringResource(R.string.no_merchant),
                style = MaterialTheme.typography.bodyLarge
            )
            val statusText =
                when (expense.status) {
                    ExpenseStatus.PENDING_CATEGORY -> stringResource(R.string.status_pending_category)
                    ExpenseStatus.PENDING_CONFIRMATION -> stringResource(R.string.status_pending_confirmation)
                    ExpenseStatus.DISCARDED -> stringResource(R.string.status_discarded)
                    ExpenseStatus.CATEGORIZED -> category?.name.orEmpty()
                }
            Text(
                listOf(expense.occurredAt.atZone(ZoneId.systemDefault()).format(DateTimeFormatterShort), statusText)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            MoneyFormatter.format(expense.amountCents, expense.currency),
            fontWeight = FontWeight.SemiBold,
            textDecoration = if (expense.status == ExpenseStatus.DISCARDED) TextDecoration.LineThrough else null
        )
    }
}
