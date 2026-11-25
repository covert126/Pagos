package com.pagos.gastos.domain.repository

import com.pagos.gastos.domain.model.Budget
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.Contribution
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.model.ListenedApp
import com.pagos.gastos.domain.model.MerchantRule
import com.pagos.gastos.domain.model.PackageFeedback
import com.pagos.gastos.domain.model.SavingsGoal
import java.time.Instant
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeAll(): Flow<List<Expense>>
    fun observeByStatus(status: ExpenseStatus): Flow<List<Expense>>
    fun observeBetween(from: Instant, to: Instant): Flow<List<Expense>>
    suspend fun getById(id: Long): Expense?
    suspend fun findBetween(from: Instant, to: Instant): List<Expense>
    suspend fun insert(expense: Expense): Long
    suspend fun update(expense: Expense)
    suspend fun delete(id: Long)
    suspend fun countByCategory(): Map<Long, Int>
}

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>
    fun observeActive(): Flow<List<Category>>
    suspend fun getAll(): List<Category>
    suspend fun getById(id: Long): Category?
    suspend fun upsert(category: Category): Long
    suspend fun ensureDefaults()
}

interface BudgetRepository {
    fun observeForMonth(yearMonth: YearMonth): Flow<List<Budget>>
    suspend fun getForCategory(categoryId: Long, yearMonth: YearMonth): Budget?
    suspend fun upsert(budget: Budget)
    suspend fun delete(id: Long)
}

interface SavingsRepository {
    fun observeGoals(): Flow<List<SavingsGoal>>
    fun observeContributions(goalId: Long): Flow<List<Contribution>>
    suspend fun getGoals(): List<SavingsGoal>
    suspend fun getGoal(id: Long): SavingsGoal?
    suspend fun upsertGoal(goal: SavingsGoal): Long
    suspend fun deleteGoal(id: Long)
    suspend fun addContribution(contribution: Contribution)
}

interface MerchantRuleRepository {
    suspend fun findForMerchant(merchant: String): MerchantRule?
    suspend fun save(rule: MerchantRule)
}

interface ListenedAppRepository {
    fun observeAll(): Flow<List<ListenedApp>>
    suspend fun isEnabled(packageName: String): Boolean
    suspend fun enabledPackages(): Set<String>
    suspend fun upsert(app: ListenedApp)
}

interface PackageFeedbackRepository {
    suspend fun get(packageName: String): PackageFeedback?
    suspend fun record(packageName: String, confirmed: Boolean)
}

interface SettingsRepository {
    val onboardingDone: Flow<Boolean>
    val consentAccepted: Flow<Boolean>
    val pinHash: Flow<String?>
    val biometricEnabled: Flow<Boolean>
    suspend fun setOnboardingDone(done: Boolean)
    suspend fun setConsentAccepted(accepted: Boolean)
    suspend fun setPinHash(hash: String?)
    suspend fun setBiometricEnabled(enabled: Boolean)
    suspend fun clear()
}

/** Wipes every piece of user data (Settings → "Borrar todos los datos"). */
interface DataWiper {
    suspend fun wipeAll()
}
