package com.pagos.gastos.domain.usecase

import com.pagos.gastos.capture.parser.TextNormalizer
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.model.MerchantRule
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.repository.MerchantRuleRepository
import com.pagos.gastos.domain.repository.PackageFeedbackRepository
import javax.inject.Inject

fun normalizeMerchant(merchant: String): String = TextNormalizer.normalize(merchant)

/** Creates (id = 0) or updates an expense. Learns the merchant → category rule when a category is set. */
class SaveExpenseUseCase
@Inject
constructor(private val expenses: ExpenseRepository, private val rules: MerchantRuleRepository) {
    suspend operator fun invoke(expense: Expense): Long {
        val status =
            when {
                expense.status == ExpenseStatus.DISCARDED -> ExpenseStatus.DISCARDED
                expense.categoryId != null -> ExpenseStatus.CATEGORIZED
                else -> ExpenseStatus.PENDING_CATEGORY
            }
        val toSave = expense.copy(status = status, merchant = expense.merchant?.trim()?.ifBlank { null })
        val id =
            if (toSave.id == 0L) {
                expenses.insert(toSave)
            } else {
                expenses.update(toSave)
                toSave.id
            }
        learnRule(toSave)
        return id
    }

    private suspend fun learnRule(expense: Expense) {
        val merchant = expense.merchant ?: return
        val categoryId = expense.categoryId ?: return
        rules.save(MerchantRule(merchantPattern = normalizeMerchant(merchant), categoryId = categoryId))
    }
}

/** Manual entry (cash or payments without notification). */
class RegisterExpenseUseCase
@Inject
constructor(private val save: SaveExpenseUseCase) {
    suspend operator fun invoke(expense: Expense): Long = save(expense.copy(id = 0, source = ExpenseSource.MANUAL))
}

/** Assigns a category (from the app or from the notification buttons). */
class CategorizeExpenseUseCase
@Inject
constructor(
    private val expenses: ExpenseRepository,
    private val save: SaveExpenseUseCase,
    private val feedback: PackageFeedbackRepository,
    private val checkBudget: CheckBudgetUseCase
) {
    suspend operator fun invoke(expenseId: Long, categoryId: Long): BudgetAlert? {
        val expense = expenses.getById(expenseId) ?: return null
        val wasPendingCapture = expense.status != ExpenseStatus.CATEGORIZED && expense.source == ExpenseSource.NOTIFICATION
        save(expense.copy(categoryId = categoryId, status = ExpenseStatus.CATEGORIZED))
        if (wasPendingCapture) expense.sourcePackage?.let { feedback.record(it, confirmed = true) }
        return checkBudget(categoryId, expense.occurredAt, addedCents = expense.amountCents)
    }
}

/** Top categories for the categorize notification: learned merchant rule first, then most used. */
class SuggestCategoriesUseCase
@Inject
constructor(
    private val categories: CategoryRepository,
    private val expenses: ExpenseRepository,
    private val rules: MerchantRuleRepository
) {
    suspend operator fun invoke(merchant: String?, limit: Int = 3): List<Category> {
        val active = categories.getAll().filter { it.isActive }
        val ruleCategory = merchant?.let { rules.findForMerchant(normalizeMerchant(it))?.categoryId }
        val usage = expenses.countByCategory()
        return active
            .sortedWith(
                compareByDescending<Category> { it.id == ruleCategory }
                    .thenByDescending { usage[it.id] ?: 0 }
                    .thenBy { it.id }
            ).take(limit)
    }
}
