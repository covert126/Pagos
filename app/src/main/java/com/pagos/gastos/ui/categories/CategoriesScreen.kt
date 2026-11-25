package com.pagos.gastos.ui.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pagos.gastos.R
import com.pagos.gastos.domain.model.Category
import com.pagos.gastos.domain.model.CategoryType
import com.pagos.gastos.domain.repository.CategoryRepository
import com.pagos.gastos.ui.components.BackTopBar
import com.pagos.gastos.ui.components.CategoryDot
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class CategoriesViewModel
@Inject
constructor(private val repository: CategoryRepository) : ViewModel() {
    val categories: StateFlow<List<Category>> =
        repository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setActive(category: Category, active: Boolean) = viewModelScope.launch { repository.upsert(category.copy(isActive = active)) }

    fun save(category: Category) = viewModelScope.launch { repository.upsert(category) }
}

private val ICONS =
    listOf("🍽️", "🚌", "💡", "🎬", "💊", "📚", "🏠", "📦", "🛒", "☕", "🐶", "👕", "🎁", "💻", "📱", "✈️", "⛽", "🏋️", "💳", "🧾")
private val COLORS =
    listOf(0xFFE57373, 0xFF64B5F6, 0xFFFFB74D, 0xFFBA68C8, 0xFF4DB6AC, 0xFF7986CB, 0xFFA1887F, 0xFF90A4AE, 0xFFF06292, 0xFFAED581)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(onBack: () -> Unit, viewModel: CategoriesViewModel = hiltViewModel()) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Category?>(null) }
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.categories), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editing = Category(name = "", icon = ICONS.first(), colorArgb = COLORS.first().toInt(), type = CategoryType.VARIABLE)
            }) { Icon(Icons.Default.Add, stringResource(R.string.new_category)) }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            items(categories, key = { it.id }) { category ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryDot(category)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        TextButton(onClick = { editing = category }) { Text(category.name) }
                        Text(
                            stringResource(
                                if (category.type ==
                                    CategoryType.FIXED
                                ) {
                                    R.string.category_fixed
                                } else {
                                    R.string.category_variable
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                    Switch(checked = category.isActive, onCheckedChange = { viewModel.setActive(category, it) })
                }
            }
        }
    }
    editing?.let { initial ->
        var name by remember(initial) { mutableStateOf(initial.name) }
        var icon by remember(initial) { mutableStateOf(initial.icon) }
        var color by remember(initial) { mutableStateOf(initial.colorArgb) }
        var type by remember(initial) { mutableStateOf(initial.type) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(if (initial.id == 0L) R.string.new_category else R.string.edit_category)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(30) }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ICONS.forEach { option ->
                            FilterChip(selected = icon == option, onClick = { icon = option }, label = { Text(option) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        COLORS.forEach { option ->
                            FilterChip(
                                selected = color == option.toInt(),
                                onClick = { color = option.toInt() },
                                label = { Text("●", color = androidx.compose.ui.graphics.Color(option.toInt())) }
                            )
                        }
                    }
                    Row {
                        FilterChip(type == CategoryType.FIXED, {
                            type = CategoryType.FIXED
                        }, { Text(stringResource(R.string.category_fixed)) })
                        Spacer(Modifier.width(8.dp))
                        FilterChip(type == CategoryType.VARIABLE, {
                            type = CategoryType.VARIABLE
                        }, { Text(stringResource(R.string.category_variable)) })
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    viewModel.save(initial.copy(name = name.trim(), icon = icon, colorArgb = color, type = type))
                    editing = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
