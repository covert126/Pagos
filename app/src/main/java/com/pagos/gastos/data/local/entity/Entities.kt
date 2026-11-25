package com.pagos.gastos.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pagos.gastos.domain.model.CategoryType
import com.pagos.gastos.domain.model.ContributionFrequency
import com.pagos.gastos.domain.model.ExpenseSource
import com.pagos.gastos.domain.model.ExpenseStatus
import java.time.Instant
import java.time.LocalDate

// Privacy: never store the full notification text, full card number or credentials.

@Entity(
    tableName = "expenses",
    indices = [Index("occurredAt"), Index("status"), Index("categoryId")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountCents: Long,
    val currency: String,
    val merchant: String?,
    val occurredAt: Instant,
    val source: ExpenseSource,
    val sourcePackage: String?,
    val note: String?,
    val status: ExpenseStatus,
    val categoryId: Long?,
    val confidence: Float?
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val colorArgb: Int,
    val type: CategoryType,
    val isActive: Boolean,
    val isDefault: Boolean
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["categoryId", "yearMonth"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val limitCents: Long,
    /** Format yyyy-MM. */
    val yearMonth: String
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetCents: Long,
    val currentCents: Long,
    val startDate: LocalDate,
    val deadline: LocalDate,
    val contributionFrequency: ContributionFrequency
)

@Entity(
    tableName = "contributions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("goalId")]
)
data class ContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amountCents: Long,
    val date: LocalDate
)

@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["merchantPattern"], unique = true)]
)
data class MerchantRuleEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val merchantPattern: String, val categoryId: Long)

@Entity(tableName = "listened_apps")
data class ListenedAppEntity(@PrimaryKey val packageName: String, val displayName: String, val enabled: Boolean)

/** Learning: confirm/discard counts per source package, used to adjust future confidence. */
@Entity(tableName = "package_feedback")
data class PackageFeedbackEntity(@PrimaryKey val packageName: String, val confirmedCount: Int, val discardedCount: Int)
