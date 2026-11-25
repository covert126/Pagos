package com.pagos.gastos.ui.savings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.domain.model.Contribution
import com.pagos.gastos.domain.model.ContributionFrequency
import com.pagos.gastos.domain.model.SavingsGoal
import com.pagos.gastos.domain.repository.SavingsRepository
import com.pagos.gastos.domain.usecase.AddContributionUseCase
import com.pagos.gastos.domain.usecase.ComputeGoalPlanUseCase
import com.pagos.gastos.domain.usecase.GoalPlan
import com.pagos.gastos.ui.components.DateFormatter
import com.pagos.gastos.ui.components.EmptyState
import com.pagos.gastos.ui.components.LabeledRow
import com.pagos.gastos.ui.components.MoneyField
import com.pagos.gastos.util.MoneyFormatter
import com.pagos.gastos.util.TimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalItem(val goal: SavingsGoal, val plan: GoalPlan)

// TODO(pregunta-abierta): ¿Varias metas de ahorro simultáneas? Hoy se permiten varias; limitar si se decide lo contrario.
@HiltViewModel
class SavingsViewModel
@Inject
constructor(
    savings: SavingsRepository,
    private val computePlan: ComputeGoalPlanUseCase,
    private val addContribution: AddContributionUseCase,
    private val time: TimeProvider
) : ViewModel() {
    val goals: StateFlow<List<GoalItem>> =
        savings
            .observeGoals()
            .map { list -> list.map { GoalItem(it, computePlan(it, time.today())) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun contribute(goalId: Long, amountCents: Long) = viewModelScope.launch {
        addContribution(Contribution(goalId = goalId, amountCents = amountCents, date = time.today()))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsScreen(onAddGoal: () -> Unit, onEditGoal: (Long) -> Unit, viewModel: SavingsViewModel = hiltViewModel()) {
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    var contributeTo by remember { mutableStateOf<GoalItem?>(null) }
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_savings)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddGoal) { Icon(Icons.Default.Add, stringResource(R.string.new_goal)) }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (goals.isEmpty()) item { EmptyState(stringResource(R.string.savings_empty)) }
            items(goals, key = { it.goal.id }) { item ->
                GoalCard(item, onClick = { onEditGoal(item.goal.id) }, onContribute = { contributeTo = item })
            }
        }
    }
    contributeTo?.let { item ->
        ContributionDialog(
            suggestedCents = item.plan.perPeriodCents,
            onConfirm = { cents ->
                viewModel.contribute(item.goal.id, cents)
                contributeTo = null
            },
            onDismiss = { contributeTo = null }
        )
    }
}

@Composable
private fun GoalCard(item: GoalItem, onClick: () -> Unit, onContribute: () -> Unit) {
    val goal = item.goal
    val plan = item.plan
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(goal.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${(plan.progress * 100).toInt()} %", fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = { plan.progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            LabeledRow(
                stringResource(R.string.goal_saved),
                "${MoneyFormatter.format(goal.currentCents)} / ${MoneyFormatter.format(goal.targetCents)}"
            )
            LabeledRow(stringResource(R.string.goal_deadline), goal.deadline.format(DateFormatter))
            when {
                plan.isCompleted -> Text(stringResource(R.string.goal_completed), color = MaterialTheme.colorScheme.primary)
                plan.isOverdue ->
                    Text(
                        stringResource(R.string.goal_overdue, MoneyFormatter.format(plan.remainingCents)),
                        color = MaterialTheme.colorScheme.error
                    )
                else ->
                    LabeledRow(
                        stringResource(frequencyLabel(goal.contributionFrequency)),
                        MoneyFormatter.format(plan.perPeriodCents)
                    )
            }
            if (!plan.isCompleted) {
                FilledTonalButton(onClick = onContribute, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(R.string.add_contribution))
                }
            }
        }
    }
}

fun frequencyLabel(frequency: ContributionFrequency) = when (frequency) {
    ContributionFrequency.DAILY -> R.string.goal_per_day
    ContributionFrequency.WEEKLY -> R.string.goal_per_week
    ContributionFrequency.MONTHLY -> R.string.goal_per_month
}

@Composable
private fun ContributionDialog(suggestedCents: Long, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(if (suggestedCents > 0) (suggestedCents / 100).toString() else "") }
    val cents = MoneyFormatter.parseInput(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_contribution)) },
        text = { MoneyField(text, { text = it }, stringResource(R.string.amount)) },
        confirmButton = {
            TextButton(enabled = cents != null, onClick = { cents?.let(onConfirm) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
