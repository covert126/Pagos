package com.pagos.gastos.ui.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.capture.CategorizePromptNotifier
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.DEFAULT_CURRENCY
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.usecase.CategorizeExpenseUseCase
import com.pagos.gastos.domain.usecase.DiscardExpenseUseCase
import com.pagos.gastos.domain.usecase.RegisterExpenseUseCase
import com.pagos.gastos.domain.usecase.SaveExpenseUseCase
import com.pagos.gastos.ui.components.BackTopBar
import com.pagos.gastos.ui.components.ConfirmDialog
import com.pagos.gastos.ui.components.DateField
import com.pagos.gastos.ui.components.MoneyField
import com.pagos.gastos.util.MoneyFormatter
import com.pagos.gastos.util.TimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExpenseEditUiState(
    val isNew: Boolean = true,
    val amountText: String = "",
    val currency: String = DEFAULT_CURRENCY,
    val merchant: String = "",
    val date: LocalDate = LocalDate.now(),
    val categoryId: Long? = null,
    val note: String = "",
    val categories: List<Category> = emptyList(),
    val original: Expense? = null,
    val amountError: Boolean = false
)

@HiltViewModel
class ExpenseEditViewModel
@Inject
constructor(
    savedState: SavedStateHandle,
    private val expenses: ExpenseRepository,
    private val categories: CategoryRepository,
    private val registerExpense: RegisterExpenseUseCase,
    private val saveExpense: SaveExpenseUseCase,
    private val categorizeExpense: CategorizeExpenseUseCase,
    private val discardExpense: DiscardExpenseUseCase,
    private val notifier: CategorizePromptNotifier,
    private val time: TimeProvider
) : ViewModel() {
    private val id: Long = savedState.get<Long>("id") ?: 0L
    private val _state = MutableStateFlow(ExpenseEditUiState(date = time.today()))
    val state: StateFlow<ExpenseEditUiState> = _state
    private val _done = Channel<Unit>(Channel.CONFLATED)
    val done = _done.receiveAsFlow()

    init {
        viewModelScope.launch {
            val cats = categories.getAll().filter { it.isActive }
            val expense = if (id > 0) expenses.getById(id) else null
            _state.value =
                if (expense == null) {
                    ExpenseEditUiState(date = time.today(), categories = cats)
                } else {
                    ExpenseEditUiState(
                        isNew = false,
                        amountText = MoneyFormatter.format(expense.amountCents, expense.currency).filter { it.isDigit() || it == ',' },
                        currency = expense.currency,
                        merchant = expense.merchant.orEmpty(),
                        date = expense.occurredAt.atZone(time.zone()).toLocalDate(),
                        categoryId = expense.categoryId,
                        note = expense.note.orEmpty(),
                        categories = cats,
                        original = expense
                    )
                }
        }
    }

    fun update(transform: (ExpenseEditUiState) -> ExpenseEditUiState) = _state.update { transform(it).copy(amountError = false) }

    fun save() {
        val s = _state.value
        val cents = MoneyFormatter.parseInput(s.amountText)
        if (cents == null) {
            _state.update { it.copy(amountError = true) }
            return
        }
        viewModelScope.launch {
            val original = s.original
            val occurredAt =
                if (original != null && original.occurredAt.atZone(time.zone()).toLocalDate() == s.date) {
                    original.occurredAt
                } else {
                    val clock = if (s.date == time.today()) LocalTime.now(time.zone()) else LocalTime.NOON
                    s.date.atTime(clock).atZone(time.zone()).toInstant()
                }
            if (original == null) {
                registerExpense(
                    Expense(
                        amountCents = cents,
                        currency = s.currency,
                        merchant = s.merchant,
                        occurredAt = occurredAt,
                        source = ExpenseSource.MANUAL,
                        note = s.note.ifBlank { null },
                        status = ExpenseStatus.PENDING_CATEGORY,
                        categoryId = s.categoryId
                    )
                )
            } else {
                val wasUncategorized = original.categoryId == null && s.categoryId != null
                val edited =
                    original.copy(
                        amountCents = cents,
                        currency = s.currency,
                        merchant = s.merchant,
                        occurredAt = occurredAt,
                        note = s.note.ifBlank { null },
                        status = if (original.status == ExpenseStatus.DISCARDED) ExpenseStatus.DISCARDED else original.status,
                        categoryId = if (wasUncategorized) null else s.categoryId
                    )
                saveExpense(edited)
                if (wasUncategorized) categorizeExpense(original.id, s.categoryId)?.let(notifier::showBudgetAlert)
                notifier.cancel(original.id)
            }
            _done.send(Unit)
        }
    }

    fun delete() = viewModelScope.launch {
        if (id > 0) {
            expenses.delete(id)
            notifier.cancel(id)
        }
        _done.send(Unit)
    }

    fun discard() = viewModelScope.launch {
        if (id > 0) {
            discardExpense(id)
            notifier.cancel(id)
        }
        _done.send(Unit)
    }
}

@Composable
fun ExpenseEditScreen(onDone: () -> Unit, viewModel: ExpenseEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.done.collect { onDone() } }
    ExpenseEditContent(
        state = state,
        onUpdate = viewModel::update,
        onSave = viewModel::save,
        onDiscard = { viewModel.discard() },
        onDelete = { viewModel.delete() },
        onBack = onDone
    )
}

/** Stateless form for manual registration / editing (RF-04, RF-11). */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditContent(
    state: ExpenseEditUiState,
    onUpdate: ((ExpenseEditUiState) -> ExpenseEditUiState) -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BackTopBar(
                title = stringResource(if (state.isNew) R.string.new_expense else R.string.edit_expense),
                onBack = onBack,
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MoneyField(
                value = state.amountText,
                onValueChange = { v -> onUpdate { it.copy(amountText = v) } },
                label = stringResource(R.string.amount),
                isError = state.amountError
            )
            if (state.amountError) {
                Text(stringResource(R.string.amount_invalid), color = MaterialTheme.colorScheme.error)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("COP", "USD").forEachIndexed { index, cur ->
                    SegmentedButton(
                        selected = state.currency == cur,
                        onClick = { onUpdate { it.copy(currency = cur) } },
                        shape = SegmentedButtonDefaults.itemShape(index, 2)
                    ) { Text(cur) }
                }
            }
            Text(stringResource(R.string.category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.categories.forEach { category ->
                    FilterChip(
                        selected = state.categoryId == category.id,
                        onClick = {
                            onUpdate { s -> s.copy(categoryId = if (s.categoryId == category.id) null else category.id) }
                        },
                        label = { Text("${category.icon} ${category.name}") }
                    )
                }
            }
            OutlinedTextField(
                value = state.merchant,
                onValueChange = { v -> onUpdate { it.copy(merchant = v.take(60)) } },
                label = { Text(stringResource(R.string.merchant)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            DateField(
                date = state.date,
                onDateChange = { d -> onUpdate { it.copy(date = d) } },
                label = stringResource(R.string.date)
            )
            OutlinedTextField(
                value = state.note,
                onValueChange = { v -> onUpdate { it.copy(note = v.take(200)) } },
                label = { Text(stringResource(R.string.note)) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.save)) }
            val original = state.original
            if (original != null && original.source != ExpenseSource.MANUAL && original.status != ExpenseStatus.DISCARDED) {
                Row {
                    OutlinedButton(onClick = onDiscard, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.not_a_purchase))
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_expense_title),
            text = stringResource(R.string.delete_expense_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
