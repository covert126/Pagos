package com.pagos.gastos.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.pagos.gastos.data.local.entity.BudgetEntity
import com.pagos.gastos.data.local.entity.CategoryEntity
import com.pagos.gastos.data.local.entity.ContributionEntity
import com.pagos.gastos.data.local.entity.ExpenseEntity
import com.pagos.gastos.data.local.entity.ListenedAppEntity
import com.pagos.gastos.data.local.entity.MerchantRuleEntity
import com.pagos.gastos.data.local.entity.PackageFeedbackEntity
import com.pagos.gastos.data.local.entity.SavingsGoalEntity
import com.pagos.gastos.domain.model.ExpenseStatus
import java.time.Instant
import kotlinx.coroutines.flow.Flow

data class CategoryCount(val categoryId: Long, val total: Int)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE status = :status ORDER BY occurredAt DESC")
    fun observeByStatus(status: ExpenseStatus): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE occurredAt >= :from AND occurredAt < :to ORDER BY occurredAt DESC")
    fun observeBetween(from: Instant, to: Instant): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE occurredAt >= :from AND occurredAt < :to")
    suspend fun findBetween(from: Instant, to: Instant): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): ExpenseEntity?

    @Insert
    suspend fun insert(entity: ExpenseEntity): Long

    @Update
    suspend fun update(entity: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT categoryId, COUNT(*) AS total FROM expenses WHERE categoryId IS NOT NULL GROUP BY categoryId")
    suspend fun countByCategory(): List<CategoryCount>
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY isActive DESC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE isActive = 1 ORDER BY id ASC")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(entity: CategoryEntity): Long

    @Insert
    suspend fun insertAll(entities: List<CategoryEntity>)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth")
    fun observeForMonth(yearMonth: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId AND yearMonth = :yearMonth LIMIT 1")
    suspend fun getForCategory(categoryId: Long, yearMonth: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SavingsDao {
    @Query("SELECT * FROM savings_goals ORDER BY deadline ASC")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY deadline ASC")
    suspend fun getGoals(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getGoal(id: Long): SavingsGoalEntity?

    @Upsert
    suspend fun upsertGoal(entity: SavingsGoalEntity): Long

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteGoal(id: Long)

    @Query("SELECT * FROM contributions WHERE goalId = :goalId ORDER BY date DESC")
    fun observeContributions(goalId: Long): Flow<List<ContributionEntity>>

    @Insert
    suspend fun insertContribution(entity: ContributionEntity)

    @Query("UPDATE savings_goals SET currentCents = currentCents + :amountCents WHERE id = :goalId")
    suspend fun addToGoal(goalId: Long, amountCents: Long)

    @Transaction
    suspend fun addContribution(entity: ContributionEntity) {
        insertContribution(entity)
        addToGoal(entity.goalId, entity.amountCents)
    }
}

@Dao
interface MerchantRuleDao {
    @Query("SELECT * FROM merchant_rules WHERE merchantPattern = :pattern LIMIT 1")
    suspend fun find(pattern: String): MerchantRuleEntity?

    @Query("SELECT * FROM merchant_rules")
    suspend fun getAll(): List<MerchantRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MerchantRuleEntity)
}

@Dao
interface ListenedAppDao {
    @Query("SELECT * FROM listened_apps ORDER BY enabled DESC, displayName ASC")
    fun observeAll(): Flow<List<ListenedAppEntity>>

    @Query("SELECT packageName FROM listened_apps WHERE enabled = 1")
    fun observeEnabledPackages(): Flow<List<String>>

    @Query("SELECT packageName FROM listened_apps WHERE enabled = 1")
    suspend fun enabledPackages(): List<String>

    @Upsert
    suspend fun upsert(entity: ListenedAppEntity)
}

@Dao
interface PackageFeedbackDao {
    @Query("SELECT * FROM package_feedback WHERE packageName = :packageName")
    suspend fun get(packageName: String): PackageFeedbackEntity?

    @Upsert
    suspend fun upsert(entity: PackageFeedbackEntity)
}
