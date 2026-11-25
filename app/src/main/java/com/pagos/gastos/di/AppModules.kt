package com.pagos.gastos.di

import android.content.Context
import androidx.room.Room
import com.pagos.gastos.capture.parser.BankTemplateJson
import com.pagos.gastos.capture.parser.BankTemplateParser
import com.pagos.gastos.capture.parser.PurchaseAnalyzer
import com.pagos.gastos.data.local.AppDatabase
import com.pagos.gastos.data.repository.BudgetRepositoryImpl
import com.pagos.gastos.data.repository.CategoryRepositoryImpl
import com.pagos.gastos.data.repository.DataWiperImpl
import com.pagos.gastos.data.repository.ExpenseRepositoryImpl
import com.pagos.gastos.data.repository.ListenedAppRepositoryImpl
import com.pagos.gastos.data.repository.MerchantRuleRepositoryImpl
import com.pagos.gastos.data.repository.PackageFeedbackRepositoryImpl
import com.pagos.gastos.data.repository.SavingsRepositoryImpl
import com.pagos.gastos.data.repository.SettingsRepositoryImpl
import com.pagos.gastos.data.security.DatabaseKeyProvider
import com.pagos.gastos.domain.repository.BudgetRepository
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.DataWiper
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.repository.ListenedAppRepository
import com.pagos.gastos.domain.repository.MerchantRuleRepository
import com.pagos.gastos.domain.repository.PackageFeedbackRepository
import com.pagos.gastos.domain.repository.SavingsRepository
import com.pagos.gastos.domain.repository.SettingsRepository
import com.pagos.gastos.util.SystemTimeProvider
import com.pagos.gastos.util.TimeProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context, keyProvider: DatabaseKeyProvider): AppDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(keyProvider.getOrCreatePassphrase())
        return Room
            .databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .openHelperFactory(factory)
            .build()
    }

    @Provides fun expenseDao(db: AppDatabase) = db.expenseDao()

    @Provides fun categoryDao(db: AppDatabase) = db.categoryDao()

    @Provides fun budgetDao(db: AppDatabase) = db.budgetDao()

    @Provides fun savingsDao(db: AppDatabase) = db.savingsDao()

    @Provides fun merchantRuleDao(db: AppDatabase) = db.merchantRuleDao()

    @Provides fun listenedAppDao(db: AppDatabase) = db.listenedAppDao()

    @Provides fun packageFeedbackDao(db: AppDatabase) = db.packageFeedbackDao()
}

@Module
@InstallIn(SingletonComponent::class)
object CaptureModule {
    private const val TEMPLATES_ASSET = "bank_templates.json"

    @Provides
    @Singleton
    fun provideTemplateParser(@ApplicationContext context: Context): BankTemplateParser {
        val templates =
            runCatching {
                context.assets.open(TEMPLATES_ASSET).bufferedReader().use { BankTemplateJson.decode(it.readText()).templates }
            }.getOrDefault(emptyList())
        return BankTemplateParser(templates)
    }

    @Provides
    @Singleton
    fun providePurchaseAnalyzer(templateParser: BankTemplateParser) = PurchaseAnalyzer(templateParser)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun expenses(impl: ExpenseRepositoryImpl): ExpenseRepository

    @Binds abstract fun categories(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds abstract fun budgets(impl: BudgetRepositoryImpl): BudgetRepository

    @Binds abstract fun savings(impl: SavingsRepositoryImpl): SavingsRepository

    @Binds abstract fun merchantRules(impl: MerchantRuleRepositoryImpl): MerchantRuleRepository

    @Binds abstract fun listenedApps(impl: ListenedAppRepositoryImpl): ListenedAppRepository

    @Binds abstract fun feedback(impl: PackageFeedbackRepositoryImpl): PackageFeedbackRepository

    @Binds abstract fun settings(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds abstract fun wiper(impl: DataWiperImpl): DataWiper

    @Binds abstract fun time(impl: SystemTimeProvider): TimeProvider
}
