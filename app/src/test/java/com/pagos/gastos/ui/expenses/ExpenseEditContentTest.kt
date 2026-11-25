package com.pagos.gastos.ui.expenses

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.CategoryType
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import com.pagos.gastos.domain.model.ExpenseStatus
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** RF-04: manual registration in a single screen (amount + category + save). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ExpenseEditContentTest {
    @get:Rule val compose = createComposeRule()

    private val categories =
        listOf(
            Category(id = 1, name = "Alimentación", icon = "🍔", colorArgb = 0, type = CategoryType.VARIABLE),
            Category(id = 2, name = "Transporte", icon = "🚌", colorArgb = 0, type = CategoryType.VARIABLE)
        )

    private var saved: ExpenseEditUiState? = null
    private var discarded = false

    private fun setContent(initial: ExpenseEditUiState) {
        compose.setContent {
            var state by remember { mutableStateOf(initial) }
            ExpenseEditContent(
                state = state,
                onUpdate = { transform -> state = transform(state) },
                onSave = { saved = state },
                onDiscard = { discarded = true },
                onDelete = {},
                onBack = {}
            )
        }
    }

    @Test
    fun manualRegistration_amountAndCategory_thenSave() {
        setContent(ExpenseEditUiState(date = LocalDate.of(2026, 11, 24), categories = categories))

        compose.onNode(hasSetTextAction() and hasText("Monto")).performTextInput("25.000")
        compose.onNodeWithText("🚌 Transporte").performClick()
        compose.onNode(hasSetTextAction() and hasText("Comercio", substring = true)).performTextInput("Taxi")
        compose.onNodeWithText("Guardar").performScrollTo().performClick()

        val result = checkNotNull(saved)
        assertEquals("25.000", result.amountText)
        assertEquals(2L, result.categoryId)
        assertEquals("Taxi", result.merchant)
        assertEquals("COP", result.currency)
    }

    @Test
    fun amountField_dropsNonNumericCharacters() {
        setContent(ExpenseEditUiState(categories = categories))

        compose.onNode(hasSetTextAction() and hasText("Monto")).performTextInput("12a3b")
        compose.onNodeWithText("Guardar").performScrollTo().performClick()

        assertEquals("123", saved!!.amountText)
    }

    @Test
    fun invalidAmount_showsError() {
        setContent(ExpenseEditUiState(categories = categories, amountError = true))

        compose.onNodeWithText("Escribe un monto válido").assertIsDisplayed()
    }

    @Test
    fun capturedExpense_canBeMarkedAsNotAPurchase() {
        val captured =
            Expense(
                id = 7,
                amountCents = 1_000_000,
                occurredAt = Instant.EPOCH,
                source = ExpenseSource.NOTIFICATION,
                status = ExpenseStatus.PENDING_CATEGORY
            )
        setContent(ExpenseEditUiState(isNew = false, amountText = "10.000", categories = categories, original = captured))

        compose.onNodeWithText("No fue una compra").performScrollTo().performClick()

        assertEquals(true, discarded)
    }
}
