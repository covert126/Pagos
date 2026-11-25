package com.pagos.gastos.data.repository

import com.pagos.gastos.data.local.entity.BudgetEntity
import com.pagos.gastos.data.local.entity.CategoryEntity
import com.pagos.gastos.data.local.entity.ContributionEntity
import com.pagos.gastos.data.local.entity.ExpenseEntity
import com.pagos.gastos.data.local.entity.ListenedAppEntity
import com.pagos.gastos.data.local.entity.SavingsGoalEntity
import com.pagos.gastos.domain.model.Budget
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.Contribution
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ListenedApp
import com.pagos.gastos.domain.model.SavingsGoal
import java.time.YearMonth

fun ExpenseEntity.toDomain() =
    Expense(id, amountCents, currency, merchant, occurredAt, source, sourcePackage, note, status, categoryId, confidence)

fun Expense.toEntity() =
    ExpenseEntity(id, amountCents, currency, merchant, occurredAt, source, sourcePackage, note, status, categoryId, confidence)

fun CategoryEntity.toDomain() = Category(id, name, icon, colorArgb, type, isActive, isDefault)

fun Category.toEntity() = CategoryEntity(id, name, icon, colorArgb, type, isActive, isDefault)

fun BudgetEntity.toDomain() = Budget(id, categoryId, limitCents, YearMonth.parse(yearMonth))

fun Budget.toEntity() = BudgetEntity(id, categoryId, limitCents, yearMonth.toString())

fun SavingsGoalEntity.toDomain() = SavingsGoal(id, name, targetCents, currentCents, startDate, deadline, contributionFrequency)

fun SavingsGoal.toEntity() = SavingsGoalEntity(id, name, targetCents, currentCents, startDate, deadline, contributionFrequency)

fun ContributionEntity.toDomain() = Contribution(id, goalId, amountCents, date)

fun Contribution.toEntity() = ContributionEntity(id, goalId, amountCents, date)

fun ListenedAppEntity.toDomain() = ListenedApp(packageName, displayName, enabled)

fun ListenedApp.toEntity() = ListenedAppEntity(packageName, displayName, enabled)
