package com.pagos.gastos.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

const val DEFAULT_CURRENCY = "COP"

enum class ExpenseSource { NOTIFICATION, SMS, MANUAL }

enum class ExpenseStatus {
    /** Medium-confidence capture: waiting for the user to answer "¿Fue una compra?". */
    PENDING_CONFIRMATION,
    PENDING_CATEGORY,
    CATEGORIZED,
    DISCARDED
}

data class Expense(
    val id: Long = 0,
    val amountCents: Long,
    val currency: String = DEFAULT_CURRENCY,
    val merchant: String? = null,
    val occurredAt: Instant,
    val source: ExpenseSource,
    val sourcePackage: String? = null,
    val note: String? = null,
    val status: ExpenseStatus,
    val categoryId: Long? = null,
    val confidence: Float? = null
)

enum class CategoryType { FIXED, VARIABLE }

data class Category(
    val id: Long = 0,
    val name: String,
    val icon: String,
    val colorArgb: Int,
    val type: CategoryType,
    val isActive: Boolean = true,
    val isDefault: Boolean = false
)

data class Budget(val id: Long = 0, val categoryId: Long, val limitCents: Long, val yearMonth: YearMonth)

enum class ContributionFrequency { DAILY, WEEKLY, MONTHLY }

data class SavingsGoal(
    val id: Long = 0,
    val name: String,
    val targetCents: Long,
    val currentCents: Long = 0,
    val startDate: LocalDate,
    val deadline: LocalDate,
    val contributionFrequency: ContributionFrequency
)

data class Contribution(val id: Long = 0, val goalId: Long, val amountCents: Long, val date: LocalDate)

data class MerchantRule(val id: Long = 0, val merchantPattern: String, val categoryId: Long)

data class ListenedApp(val packageName: String, val displayName: String, val enabled: Boolean)

/** Learned per-package feedback: how often captures from this app were confirmed or discarded. */
data class PackageFeedback(val packageName: String, val confirmedCount: Int, val discardedCount: Int)
