package com.pagos.gastos.ui.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.domain.repository.ExpenseRepository
import com.pagos.gastos.domain.usecase.ComputeSpendingStatsUseCase
import com.pagos.gastos.domain.usecase.SpendingStats
import com.pagos.gastos.domain.usecase.StatsPeriod
import com.pagos.gastos.ui.components.CategoryDot
import com.pagos.gastos.ui.components.EmptyState
import com.pagos.gastos.ui.components.LocaleCo
import com.pagos.gastos.util.MoneyFormatter
import com.pagos.gastos.util.TimeProvider
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ChartsUiState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val stats: SpendingStats? = null,
    val categories: Map<Long, Category> = emptyMap()
)

@HiltViewModel
class ChartsViewModel
@Inject
constructor(
    expenses: ExpenseRepository,
    categories: CategoryRepository,
    computeStats: ComputeSpendingStatsUseCase,
    time: TimeProvider
) : ViewModel() {
    private val period = MutableStateFlow(StatsPeriod.WEEK)

    val state: StateFlow<ChartsUiState> =
        combine(expenses.observeAll(), categories.observeAll(), period) { all, cats, p ->
            ChartsUiState(p, computeStats(all, p, time.today(), time.zone()), cats.associateBy { it.id })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChartsUiState())

    fun setPeriod(value: StatsPeriod) {
        period.value = value
    }
}

private val dayLabel = DateTimeFormatter.ofPattern("d/M", LocaleCo)
private val monthLabel = DateTimeFormatter.ofPattern("MMM", LocaleCo)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartsScreen(viewModel: ChartsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_charts)) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val periods = listOf(
                StatsPeriod.DAY to R.string.period_day,
                StatsPeriod.WEEK to R.string.period_week,
                StatsPeriod.MONTH to R.string.period_month
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                periods.forEachIndexed { index, (period, label) ->
                    SegmentedButton(
                        selected = state.period == period,
                        onClick = { viewModel.setPeriod(period) },
                        shape = SegmentedButtonDefaults.itemShape(index, periods.size)
                    ) { Text(stringResource(label)) }
                }
            }
            val stats = state.stats ?: return@Column
            SummaryCard(stats)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.charts_evolution), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SpendingColumnChart(stats)
                }
            }
            Text(stringResource(R.string.charts_distribution), style = MaterialTheme.typography.titleMedium)
            if (stats.byCategory.isEmpty()) {
                EmptyState(stringResource(R.string.charts_no_data))
            } else {
                stats.byCategory.forEach { item ->
                    val category = item.categoryId?.let { state.categories[it] }
                    val fraction = if (stats.currentTotalCents > 0) item.totalCents.toFloat() / stats.currentTotalCents else 0f
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryDot(category)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(category?.name ?: stringResource(R.string.uncategorized), modifier = Modifier.weight(1f))
                                Text("${(fraction * 100).toInt()} %  ·  ${MoneyFormatter.format(item.totalCents)}")
                            }
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = category?.let { Color(it.colorArgb) } ?: MaterialTheme.colorScheme.outline,
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
            if (stats.otherCurrencyCount > 0) {
                Text(
                    stringResource(R.string.charts_other_currency, stats.otherCurrencyCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(stats: SpendingStats) {
    val (current, previous) =
        when (stats.period) {
            StatsPeriod.DAY -> R.string.charts_today to R.string.charts_yesterday
            StatsPeriod.WEEK -> R.string.charts_this_week to R.string.charts_last_week
            StatsPeriod.MONTH -> R.string.charts_this_month to R.string.charts_last_month
        }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(current), style = MaterialTheme.typography.labelMedium)
                Text(
                    MoneyFormatter.format(stats.currentTotalCents),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(previous), style = MaterialTheme.typography.labelMedium)
                Text(MoneyFormatter.format(stats.previousTotalCents), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun SpendingColumnChart(stats: SpendingStats) {
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(stats.buckets) {
        val labels =
            stats.buckets.map {
                when (stats.period) {
                    StatsPeriod.DAY, StatsPeriod.WEEK -> it.start.format(dayLabel)
                    StatsPeriod.MONTH -> it.start.format(monthLabel)
                }
            }
        producer.runTransaction {
            // Chart values in whole pesos (display only; storage stays in cents).
            columnModel { series(stats.buckets.map { it.totalCents / 100.0 }) }
            // Labels travel with the data so they never get out of sync when the period changes
            // (Vico throws if a formatter returns a blank label).
            extras { it[BottomLabelsKey] = labels }
        }
    }
    val bottomFormatter =
        remember {
            object : CartesianValueFormatter {
                override fun format(
                    context: CartesianMeasuringContext,
                    value: Double,
                    verticalAxisPosition: Axis.Position.Vertical?
                ): CharSequence = context.model.extraStore
                    .getOrNull(BottomLabelsKey)
                    ?.getOrNull(value.toInt())
                    ?.takeIf { it.isNotBlank() } ?: MISSING_LABEL
            }
        }
    val startFormatter =
        remember {
            object : CartesianValueFormatter {
                override fun format(
                    context: CartesianMeasuringContext,
                    value: Double,
                    verticalAxisPosition: Axis.Position.Vertical?
                ): CharSequence = compactPesos(value)
            }
        }
    CartesianChartHost(
        chart =
        rememberCartesianChart(
            rememberColumnCartesianLayer(),
            startAxis = VerticalAxis.rememberStart(valueFormatter = startFormatter),
            bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter)
        ),
        modelProducer = producer,
        modifier = Modifier.fillMaxWidth().height(220.dp)
    )
}

private val BottomLabelsKey = ExtraStore.Key<List<String>>()
private const val MISSING_LABEL = "–"

private fun compactPesos(value: Double): String = when {
    value >= 1_000_000 -> "$${"%.1f".format(LocaleCo, value / 1_000_000)} M"
    value >= 1_000 -> "$${(value / 1_000).toInt()} mil"
    else -> "$${value.toInt()}"
}
