package com.pagos.gastos.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.pagos.gastos.data.local.dao.BudgetDao
import com.pagos.gastos.data.local.dao.CategoryDao
import com.pagos.gastos.data.local.dao.ExpenseDao
import com.pagos.gastos.data.local.dao.ListenedAppDao
import com.pagos.gastos.data.local.dao.MerchantRuleDao
import com.pagos.gastos.data.local.dao.PackageFeedbackDao
import com.pagos.gastos.data.local.dao.SavingsDao
import com.pagos.gastos.data.local.entity.BudgetEntity
import com.pagos.gastos.data.local.entity.CategoryEntity
import com.pagos.gastos.data.local.entity.ContributionEntity
import com.pagos.gastos.data.local.entity.ExpenseEntity
import com.pagos.gastos.data.local.entity.ListenedAppEntity
import com.pagos.gastos.data.local.entity.MerchantRuleEntity
import com.pagos.gastos.data.local.entity.PackageFeedbackEntity
import com.pagos.gastos.data.local.entity.SavingsGoalEntity
import java.time.Instant
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun instantToLong(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun longToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun localDateToString(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun stringToLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
}

@Database(
    entities = [
        ExpenseEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        ContributionEntity::class,
        MerchantRuleEntity::class,
        ListenedAppEntity::class,
        PackageFeedbackEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao

    abstract fun categoryDao(): CategoryDao

    abstract fun budgetDao(): BudgetDao

    abstract fun savingsDao(): SavingsDao

    abstract fun merchantRuleDao(): MerchantRuleDao

    abstract fun listenedAppDao(): ListenedAppDao

    abstract fun packageFeedbackDao(): PackageFeedbackDao

    companion object {
        const val NAME = "gastos.db"
    }
}
