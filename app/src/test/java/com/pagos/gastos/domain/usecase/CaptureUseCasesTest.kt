package com.pagos.gastos.domain.usecase

import com.pagos.gastos.capture.parser.BankTemplateParser
import com.pagos.gastos.capture.parser.NotificationInput
import com.pagos.gastos.capture.parser.PurchaseAnalyzer
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.repository.PackageFeedbackRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CaptureUseCasesTest {
    private val expenses = mockk<ExpenseRepository>(relaxed = true)
    private val feedback = mockk<PackageFeedbackRepository>(relaxed = true)
    private val process = ProcessNotificationUseCase(PurchaseAnalyzer(BankTemplateParser(emptyList())), expenses, feedback)
    private val now = Instant.parse("2026-11-22T15:00:00Z")

    private fun input(text: String) = NotificationInput("com.bank", "Banco", text, null, now)

    @Test
    fun `high confidence purchase is stored pending category`() = runTest {
        coEvery { feedback.get(any()) } returns null
        coEvery { expenses.findBetween(any(), any()) } returns emptyList()
        val saved = slot<Expense>()
        coEvery { expenses.insert(capture(saved)) } returns 7

        val outcome = process(input("Compra aprobada por \$25.000 en EXITO con tu tarjeta ****0000"))

        assertTrue(outcome is CaptureOutcome.NeedsCategory)
        assertEquals(7, (outcome as CaptureOutcome.NeedsCategory).expense.id)
        assertEquals(ExpenseStatus.PENDING_CATEGORY, saved.captured.status)
        assertEquals(2_500_000, saved.captured.amountCents)
        assertEquals("EXITO", saved.captured.merchant)
        assertEquals(ExpenseSource.NOTIFICATION, saved.captured.source)
    }

    @Test
    fun `medium confidence asks for confirmation`() = runTest {
        coEvery { feedback.get(any()) } returns null
        coEvery { expenses.findBetween(any(), any()) } returns emptyList()
        coEvery { expenses.insert(any()) } returns 3

        val outcome = process(input("Movimiento de \$40.000 en TIENDA DEMO"))

        assertTrue(outcome is CaptureOutcome.NeedsConfirmation)
        assertEquals(ExpenseStatus.PENDING_CONFIRMATION, (outcome as CaptureOutcome.NeedsConfirmation).expense.status)
    }

    @Test
    fun `otp and received transfers are ignored without storing`() = runTest {
        coEvery { feedback.get(any()) } returns null
        assertEquals(CaptureOutcome.Ignored, process(input("Tu codigo OTP para la compra de \$25.000 es 000000")))
        assertEquals(CaptureOutcome.Ignored, process(input("Recibiste \$100.000 de NOMBRE")))
        coVerify(exactly = 0) { expenses.insert(any()) }
    }

    @Test
    fun `duplicate notification is not stored twice`() = runTest {
        coEvery { feedback.get(any()) } returns null
        coEvery { expenses.findBetween(any(), any()) } returns
            listOf(
                Expense(
                    amountCents = 2_500_000,
                    occurredAt = now.minusSeconds(30),
                    source = ExpenseSource.NOTIFICATION,
                    sourcePackage = "com.bank",
                    status = ExpenseStatus.PENDING_CATEGORY
                )
            )
        assertEquals(CaptureOutcome.Duplicate, process(input("Compra aprobada por \$25.000 en EXITO")))
        coVerify(exactly = 0) { expenses.insert(any()) }
    }

    @Test
    fun `wallet and bank notifying the same purchase is stored once`() = runTest {
        coEvery { feedback.get(any()) } returns null
        val fromWallet =
            Expense(
                id = 5,
                amountCents = 2_500_000,
                merchant = null,
                occurredAt = now.minusSeconds(5),
                source = ExpenseSource.NOTIFICATION,
                sourcePackage = "com.wallet",
                status = ExpenseStatus.PENDING_CATEGORY
            )
        coEvery { expenses.findBetween(any(), any()) } returns listOf(fromWallet)
        val updated = slot<Expense>()
        coEvery { expenses.update(capture(updated)) } returns Unit

        // Second notification comes from another package (the bank) and names the merchant
        val outcome = process(input("Compra aprobada por \$25.000 en EXITO con tu tarjeta ****0000"))

        assertEquals(CaptureOutcome.Duplicate, outcome)
        coVerify(exactly = 0) { expenses.insert(any()) }
        // The stored expense keeps its id and gains the merchant it lacked
        assertEquals(5, updated.captured.id)
        assertEquals("EXITO", updated.captured.merchant)
    }

    @Test
    fun `confirming records learning feedback`() = runTest {
        val pending =
            Expense(
                id = 3,
                amountCents = 1,
                occurredAt = now,
                source = ExpenseSource.NOTIFICATION,
                sourcePackage = "com.bank",
                status = ExpenseStatus.PENDING_CONFIRMATION
            )
        coEvery { expenses.getById(3) } returns pending
        val updated = ConfirmPurchaseUseCase(expenses, feedback)(3, wasPurchase = false)
        assertEquals(ExpenseStatus.DISCARDED, updated?.status)
        coVerify { feedback.record("com.bank", confirmed = false) }
    }
}
