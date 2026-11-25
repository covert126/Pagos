package com.pagos.gastos.ui.savings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.domain.model.ContributionFrequency
import com.pagos.gastos.domain.model.SavingsGoal
import com.pagos.gastos.domain.repository.SavingsRepository
import com.pagos.gastos.domain.usecase.ComputeGoalPlanUseCase
import com.pagos.gastos.domain.usecase.SaveGoalUseCase
import com.pagos.gastos.ui.components.BackTopBar
import com.pagos.gastos.ui.components.ConfirmDialog
import com.pagos.gastos.ui.components.DateField
import com.pagos.gastos.ui.components.LabeledRow
import com.pagos.gastos.ui.components.MoneyField
import com.pagos.gastos.util.MoneyFormatter
import com.pagos.gastos.util.TimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val DEFAULT_GOAL_MONTHS = 6L

data class GoalEditUiState(
    val isNew: Boolean = true,
    val name: String = "",
    val targetText: String = "",
    val currentCents: Long = 0,
    val startDate: LocalDate = LocalDate.now(),
    val deadline: LocalDate = LocalDate.now().plusMonths(DEFAULT_GOAL_MONTHS),
    val frequency: ContributionFrequency = ContributionFrequency.MONTHLY,
    val error: Boolean = false
)

@HiltViewModel
class GoalEditViewModel
@Inject
constructor(
    savedState: SavedStateHandle,
    private val savings: SavingsRepository,
    private val saveGoal: SaveGoalUseCase,
    val computePlan: ComputeGoalPlanUseCase,
    val time: TimeProvider
) : ViewModel() {
    private val id: Long = savedState.get<Long>("id") ?: 0L
    private val _state = MutableStateFlow(GoalEditUiState(startDate = time.today(), deadline = time.today().plusMonths(6)))
    val state: StateFlow<GoalEditUiState> = _state
    private val _done = Channel<Unit>(Channel.CONFLATED)
    val done = _done.receiveAsFlow()

    init {
        if (id > 0) {
            viewModelScope.launch {
                savings.getGoal(id)?.let { g ->
                    _state.value =
                        GoalEditUiState(
                            isNew = false,
                            name = g.name,
                            targetText = (g.targetCents / 100).toString(),
                            currentCents = g.currentCents,
                            startDate = g.startDate,
                            deadline = g.deadline,
                            frequency = g.contributionFrequency
                        )
                }
            }
        }
    }

    fun update(transform: (GoalEditUiState) -> GoalEditUiState) = _state.update { transform(it).copy(error = false) }

    fun previewGoal(s: GoalEditUiState): SavingsGoal? {
        val target = MoneyFormatter.parseInput(s.targetText) ?: return null
        return SavingsGoal(id, s.name.trim(), target, s.currentCents, s.startDate, s.deadline, s.frequency)
    }

    fun save() {
        val goal = previewGoal(_state.value)
        if (goal == null || goal.name.isBlank() || goal.deadline.isBefore(goal.startDate)) {
            _state.update { it.copy(error = true) }
            return
        }
        viewModelScope.launch {
            saveGoal(goal)
            _done.send(Unit)
        }
    }

    fun delete() = viewModelScope.launch {
        savings.deleteGoal(id)
        _done.send(Unit)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalEditScreen(onDone: () -> Unit, viewModel: GoalEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.done.collect { onDone() } }
    Scaffold(
        topBar = {
            BackTopBar(
                title = stringResource(if (state.isNew) R.string.new_goal else R.string.edit_goal),
                onBack = onDone,
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = { v -> viewModel.update { it.copy(name = v.take(50)) } },
                label = { Text(stringResource(R.string.goal_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            MoneyField(state.targetText, { v -> viewModel.update { it.copy(targetText = v) } }, stringResource(R.string.goal_target))
            DateField(state.startDate, { d -> viewModel.update { it.copy(startDate = d) } }, stringResource(R.string.goal_start))
            DateField(state.deadline, { d -> viewModel.update { it.copy(deadline = d) } }, stringResource(R.string.goal_deadline))
            Text(stringResource(R.string.goal_frequency), style = MaterialTheme.typography.labelLarge)
            val options =
                listOf(
                    ContributionFrequency.DAILY to R.string.frequency_daily,
                    ContributionFrequency.WEEKLY to R.string.frequency_weekly,
                    ContributionFrequency.MONTHLY to R.string.frequency_monthly
                )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, (freq, label) ->
                    SegmentedButton(
                        selected = state.frequency == freq,
                        onClick = { viewModel.update { it.copy(frequency = freq) } },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size)
                    ) { Text(stringResource(label)) }
                }
            }
            viewModel.previewGoal(state)?.let { goal ->
                val plan = viewModel.computePlan(goal, viewModel.time.today())
                if (!plan.isCompleted && !plan.isOverdue) {
                    LabeledRow(stringResource(frequencyLabel(goal.contributionFrequency)), MoneyFormatter.format(plan.perPeriodCents))
                    LabeledRow(stringResource(R.string.goal_periods_left), plan.periodsLeft.toString())
                }
            }
            if (state.error) Text(stringResource(R.string.goal_invalid), color = MaterialTheme.colorScheme.error)
            Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.save)) }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_goal_title),
            text = stringResource(R.string.delete_goal_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
