package com.pagos.gastos.data.repository

import android.content.Context
import com.pagos.gastos.R
import com.pagos.gastos.data.local.dao.BudgetDao
import com.pagos.gastos.data.local.dao.CategoryDao
import com.pagos.gastos.data.local.dao.ExpenseDao
import com.pagos.gastos.data.local.dao.ListenedAppDao
import com.pagos.gastos.data.local.dao.MerchantRuleDao
import com.pagos.gastos.data.local.dao.PackageFeedbackDao
import com.pagos.gastos.data.local.dao.SavingsDao
import com.pagos.gastos.data.local.entity.CategoryEntity
import com.pagos.gastos.data.local.entity.MerchantRuleEntity
import com.pagos.gastos.data.local.entity.PackageFeedbackEntity
import com.pagos.gastos.domain.model.Budget
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.CategoryType
import com.pagos.gastos.domain.model.Contribution
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.model.ListenedApp
import com.pagos.gastos.domain.model.MerchantRule
import com.pagos.gastos.domain.model.PackageFeedback
import com.pagos.gastos.domain.model.SavingsGoal
import com.pagos.gastos.domain.repository.BudgetRepository
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.repository.ListenedAppRepository
import com.pagos.gastos.domain.repository.MerchantRuleRepository
import com.pagos.gastos.domain.repository.PackageFeedbackRepository
import com.pagos.gastos.domain.repository.SavingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class ExpenseRepositoryImpl
@Inject
constructor(private val dao: ExpenseDao) : ExpenseRepository {
    override fun observeAll(): Flow<List<Expense>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeByStatus(status: ExpenseStatus) = dao.observeByStatus(status).map { list -> list.map { it.toDomain() } }

    override fun observeBetween(from: Instant, to: Instant) = dao.observeBetween(from, to).map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long) = dao.getById(id)?.toDomain()

    override suspend fun findBetween(from: Instant, to: Instant) = dao.findBetween(from, to).map { it.toDomain() }

    override suspend fun insert(expense: Expense) = dao.insert(expense.toEntity().copy(id = 0))

    override suspend fun update(expense: Expense) = dao.update(expense.toEntity())

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun countByCategory() = dao.countByCategory().associate { it.categoryId to it.total }
}

@Singleton
class CategoryRepositoryImpl
@Inject
constructor(private val dao: CategoryDao, @param:ApplicationContext private val context: Context) :
    CategoryRepository {
    private val seedLock = Mutex()

    override fun observeAll() = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeActive() = dao.observeActive().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll() = dao.getAll().map { it.toDomain() }

    override suspend fun getById(id: Long) = dao.getById(id)?.toDomain()

    override suspend fun upsert(category: Category): Long {
        val rowId = dao.upsert(category.toEntity())
        return if (category.id != 0L) category.id else rowId
    }

    override suspend fun ensureDefaults() = seedLock.withLock {
        if (dao.count() > 0) return@withLock
        dao.insertAll(
            DEFAULTS.map { (nameRes, icon, color, type) ->
                CategoryEntity(
                    name = context.getString(nameRes),
                    icon = icon,
                    colorArgb = color.toInt(),
                    type = type,
                    isActive = true,
                    isDefault = true
                )
            }
        )
    }

    private companion object {
        val DEFAULTS =
            listOf(
                DefaultCategory(R.string.category_food, "🍽️", 0xFFE57373, CategoryType.VARIABLE),
                DefaultCategory(R.string.category_transport, "🚌", 0xFF64B5F6, CategoryType.VARIABLE),
                DefaultCategory(R.string.category_services, "💡", 0xFFFFB74D, CategoryType.FIXED),
                DefaultCategory(R.string.category_leisure, "🎬", 0xFFBA68C8, CategoryType.VARIABLE),
                DefaultCategory(R.string.category_health, "💊", 0xFF4DB6AC, CategoryType.VARIABLE),
                DefaultCategory(R.string.category_education, "📚", 0xFF7986CB, CategoryType.FIXED),
                DefaultCategory(R.string.category_home, "🏠", 0xFFA1887F, CategoryType.FIXED),
                DefaultCategory(R.string.category_other, "📦", 0xFF90A4AE, CategoryType.VARIABLE)
            )
    }

    private data class DefaultCategory(val nameRes: Int, val icon: String, val color: Long, val type: CategoryType)
}

@Singleton
class BudgetRepositoryImpl
@Inject
constructor(private val dao: BudgetDao) : BudgetRepository {
    override fun observeForMonth(yearMonth: YearMonth) =
        dao.observeForMonth(yearMonth.toString()).map { list -> list.map { it.toDomain() } }

    override suspend fun getForCategory(categoryId: Long, yearMonth: YearMonth) =
        dao.getForCategory(categoryId, yearMonth.toString())?.toDomain()

    override suspend fun upsert(budget: Budget) {
        val existing = dao.getForCategory(budget.categoryId, budget.yearMonth.toString())
        dao.upsert(budget.toEntity().copy(id = existing?.id ?: budget.id))
    }

    override suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class SavingsRepositoryImpl
@Inject
constructor(private val dao: SavingsDao) : SavingsRepository {
    override fun observeGoals() = dao.observeGoals().map { list -> list.map { it.toDomain() } }

    override fun observeContributions(goalId: Long) = dao.observeContributions(goalId).map { list -> list.map { it.toDomain() } }

    override suspend fun getGoals() = dao.getGoals().map { it.toDomain() }

    override suspend fun getGoal(id: Long) = dao.getGoal(id)?.toDomain()

    override suspend fun upsertGoal(goal: SavingsGoal): Long {
        val rowId = dao.upsertGoal(goal.toEntity())
        return if (goal.id != 0L) goal.id else rowId
    }

    override suspend fun deleteGoal(id: Long) = dao.deleteGoal(id)

    override suspend fun addContribution(contribution: Contribution) = dao.addContribution(contribution.toEntity())
}

@Singleton
class MerchantRuleRepositoryImpl
@Inject
constructor(private val dao: MerchantRuleDao) : MerchantRuleRepository {
    override suspend fun findForMerchant(merchant: String) =
        dao.find(merchant)?.let { MerchantRule(it.id, it.merchantPattern, it.categoryId) }

    override suspend fun save(rule: MerchantRule) {
        val existing = dao.find(rule.merchantPattern)
        dao.upsert(MerchantRuleEntity(existing?.id ?: 0, rule.merchantPattern, rule.categoryId))
    }
}

@Singleton
class ListenedAppRepositoryImpl
@Inject
constructor(private val dao: ListenedAppDao) : ListenedAppRepository {
    override fun observeAll(): Flow<List<ListenedApp>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun isEnabled(packageName: String) = packageName in enabledPackages()

    override suspend fun enabledPackages() = dao.enabledPackages().toSet()

    override suspend fun upsert(app: ListenedApp) = dao.upsert(app.toEntity())

    fun observeEnabledPackages(): Flow<Set<String>> = dao.observeEnabledPackages().map { it.toSet() }
}

@Singleton
class PackageFeedbackRepositoryImpl
@Inject
constructor(private val dao: PackageFeedbackDao) : PackageFeedbackRepository {
    private val lock = Mutex()

    override suspend fun get(packageName: String) =
        dao.get(packageName)?.let { PackageFeedback(it.packageName, it.confirmedCount, it.discardedCount) }

    override suspend fun record(packageName: String, confirmed: Boolean) = lock.withLock {
        val current = dao.get(packageName) ?: PackageFeedbackEntity(packageName, 0, 0)
        dao.upsert(
            if (confirmed) {
                current.copy(confirmedCount = current.confirmedCount + 1)
            } else {
                current.copy(discardedCount = current.discardedCount + 1)
            }
        )
    }
}
