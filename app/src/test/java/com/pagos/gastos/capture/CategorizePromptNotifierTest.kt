package com.pagos.gastos.capture

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.CategoryType
import com.pagos.gastos.domain.model.Expense
import com.pagos.gastos.domain.model.ExpenseSource
import com.pagos.gastos.domain.model.ExpenseStatus
import com.pagos.gastos.domain.usecase.CaptureOutcome
import com.pagos.gastos.domain.usecase.SuggestCategoriesUseCase
import io.mockk.coEvery
import io.mockk.mockk
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** RF-03: our own notification offers the top 3 categories as buttons wired to [CategorizeActionReceiver]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CategorizePromptNotifierTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val suggest = mockk<SuggestCategoriesUseCase>()
    private val notifier = CategorizePromptNotifier(app, suggest)

    private val categories =
        listOf(
            Category(id = 1, name = "Alimentación", icon = "🍔", colorArgb = 0, type = CategoryType.VARIABLE),
            Category(id = 2, name = "Transporte", icon = "🚌", colorArgb = 0, type = CategoryType.VARIABLE),
            Category(id = 3, name = "Ocio", icon = "🎬", colorArgb = 0, type = CategoryType.VARIABLE)
        )

    private val expense =
        Expense(
            id = 42,
            amountCents = 2_500_000,
            merchant = "EXITO",
            occurredAt = Instant.EPOCH,
            source = ExpenseSource.NOTIFICATION,
            status = ExpenseStatus.PENDING_CATEGORY
        )

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        coEvery { suggest(any(), any()) } returns categories
        notifier.createChannels()
    }

    private fun postedNotification(): Notification {
        val all = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
        assertEquals(1, all.size)
        return all.single()
    }

    @Test
    fun `categorize notification shows top 3 categories wired to the receiver`() {
        runBlocking { notifier.onCapture(CaptureOutcome.NeedsCategory(expense)) }

        val notification = postedNotification()
        assertEquals(CategorizePromptNotifier.CHANNEL_CAPTURE, notification.channelId)
        assertTrue(notification.extras.getString(NotificationCompat.EXTRA_TITLE).orEmpty().contains("EXITO"))
        assertEquals(listOf("🍔 Alimentación", "🚌 Transporte", "🎬 Ocio"), notification.actions.map { it.title.toString() })

        notification.actions.forEachIndexed { index, action ->
            val intent = shadowOf(action.actionIntent).savedIntent
            assertEquals(CategorizeActionReceiver.ACTION_CATEGORIZE, intent.action)
            assertEquals(42L, intent.getLongExtra(CategorizeActionReceiver.EXTRA_EXPENSE_ID, -1))
            assertEquals(categories[index].id, intent.getLongExtra(CategorizeActionReceiver.EXTRA_CATEGORY_ID, -1))
        }
        // Tapping the body ("Más") opens the app on that expense.
        assertTrue(shadowOf(notification.contentIntent).isActivity)
    }

    @Test
    fun `medium confidence asks Si or No`() {
        runBlocking { notifier.onCapture(CaptureOutcome.NeedsConfirmation(expense)) }

        val notification = postedNotification()
        assertEquals(listOf("Sí", "No"), notification.actions.map { it.title.toString() })
        val answers =
            notification.actions.map {
                val intent = shadowOf(it.actionIntent).savedIntent
                assertEquals(CategorizeActionReceiver.ACTION_CONFIRM, intent.action)
                intent.getBooleanExtra(CategorizeActionReceiver.EXTRA_IS_PURCHASE, false)
            }
        assertEquals(listOf(true, false), answers)
    }

    @Test
    fun `duplicates and ignored captures post nothing`() {
        runBlocking {
            notifier.onCapture(CaptureOutcome.Duplicate)
            notifier.onCapture(CaptureOutcome.Ignored)
        }
        assertTrue(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.isEmpty())
    }

    @Test
    fun `cancel removes the prompt`() {
        runBlocking { notifier.onCapture(CaptureOutcome.NeedsCategory(expense)) }
        notifier.cancel(expense.id)
        assertTrue(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.isEmpty())
    }
}
