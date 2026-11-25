package com.pagos.gastos.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.capture.CategorizePromptNotifier
import com.pagos.gastos.capture.FinancialAppDetector
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.DEFAULT_CURRENCY
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.repository.ListenedAppRepository
import com.pagos.gastos.domain.usecase.BudgetAlert
import com.pagos.gastos.domain.usecase.CategorizeExpenseUseCase
import com.pagos.gastos.domain.usecase.ConfirmPurchaseUseCase
import com.pagos.gastos.domain.usecase.DiscardExpenseUseCase
import com.pagos.gastos.domain.usecase.countsAsSpending
import com.pagos.gastos.util.TimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val monthTotalCents: Long = 0,
    val previousMonthTotalCents: Long = 0,
    val pendingCategory: List<Expense> = emptyList(),
    val pendingConfirmation: List<Expense> = emptyList(),
    val categories: List<Category> = emptyList(),
    val topCategories: List<Pair<Category, Long>> = emptyList(),
    val listenerGranted: Boolean = true,
    val hasEnabledApps: Boolean = true
)

@HiltViewModel
class HomeViewModel
@Inject
constructor(
    expenses: ExpenseRepository,
    categories: CategoryRepository,
    listenedApps: ListenedAppRepository,
    private val detector: FinancialAppDetector,
    private val categorizeExpense: CategorizeExpenseUseCase,
    private val confirmPurchase: ConfirmPurchaseUseCase,
    private val discardExpense: DiscardExpenseUseCase,
    private val notifier: CategorizePromptNotifier,
    private val time: TimeProvider,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    private val listenerGranted = MutableStateFlow(detector.isListenerPermissionGranted())
    private val _events = Channel<BudgetAlert>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val month = YearMonth.from(time.today())
    private val from = month.minusMonths(1).atDay(1).atStartOfDay(time.zone()).toInstant()
    private val split = month.atDay(1).atStartOfDay(time.zone()).toInstant()
    private val to = month.plusMonths(1).atDay(1).atStartOfDay(time.zone()).toInstant()

    val state: StateFlow<HomeUiState> =
        combine(
            expenses.observeAll(),
            categories.observeActive(),
            listenedApps.observeAll(),
            listenerGranted
        ) { all, cats, apps, granted ->
            val local = all.filter { it.countsAsSpending() && it.currency == DEFAULT_CURRENCY }
            val thisMonth = local.filter { it.occurredAt >= split && it.occurredAt < to }
            val lastMonth = local.filter { it.occurredAt >= from && it.occurredAt < split }
            val byCategory = cats.associateBy { it.id }
            HomeUiState(
                monthTotalCents = thisMonth.sumOf { it.amountCents },
                previousMonthTotalCents = lastMonth.sumOf { it.amountCents },
                pendingCategory = all.filter { it.status == ExpenseStatus.PENDING_CATEGORY },
                pendingConfirmation = all.filter { it.status == ExpenseStatus.PENDING_CONFIRMATION },
                categories = cats,
                topCategories =
                thisMonth
                    .filter { it.categoryId != null }
                    .groupBy { it.categoryId }
                    .mapNotNull { (id, list) -> byCategory[id]?.let { it to list.sumOf { e -> e.amountCents } } }
                    .sortedByDescending { it.second }
                    .take(TOP_CATEGORIES),
                listenerGranted = granted,
                hasEnabledApps = apps.any { it.enabled }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun refreshPermission() {
        listenerGranted.value = detector.isListenerPermissionGranted()
    }

    fun openListenerSettings() {
        context.startActivity(detector.listenerSettingsIntent())
    }

    fun categorize(expenseId: Long, categoryId: Long) = viewModelScope.launch {
        notifier.cancel(expenseId)
        categorizeExpense(expenseId, categoryId)?.let { _events.send(it) }
    }

    fun confirm(expenseId: Long, wasPurchase: Boolean) = viewModelScope.launch {
        notifier.cancel(expenseId)
        confirmPurchase(expenseId, wasPurchase)
    }

    fun discard(expenseId: Long) = viewModelScope.launch {
        notifier.cancel(expenseId)
        discardExpense(expenseId)
    }

    private companion object {
        const val TOP_CATEGORIES = 5
    }
}
