package com.tantalum.onefinance.feature.categories

import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.app.UndoMessage
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.PrimaryFab
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.DateRanges
import com.tantalum.onefinance.data.repository.CategoryRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.domain.model.Category
import com.tantalum.onefinance.feature.common.BackTopBar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate

data class CategoryRow(val category: Category, val thisMonth: Money)

class CategoriesViewModel(private val repo: CategoryRepository, transactions: TransactionRepository, private val undoBus: UndoBus) : ViewModel() {
    val state: StateFlow<List<CategoryRow>> = combine(repo.categories, transactions.expenseByCategory(DateRanges.month(LocalDate.now()))) { cats, totals ->
        val byId = totals.associateBy { it.categoryId }
        cats.map { CategoryRow(it, Money(byId[it.id]?.total ?: 0)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(c: Category) = viewModelScope.launch { if (c.id == 0L) repo.add(c.name, c.color) else repo.update(c) }
    fun archive(c: Category, text: String, undo: String) = viewModelScope.launch {
        repo.archive(c); undoBus.post(UndoMessage(text, undo) { repo.update(c) })
    }
    fun move(index: Int, delta: Int) = viewModelScope.launch {
        val list = state.value.map { it.category }.toMutableList()
        val target = index + delta
        if (target !in list.indices) return@launch
        list.add(target, list.removeAt(index))
        repo.reorder(list)
    }
}

/** Preset swatches tuned for contrast on light and dark surfaces. */
val CategoryPalette = listOf(
    0xFF2E9E6B, 0xFF1A4BE0, 0xFF0E9CB8, 0xFFE0A030, 0xFFD1453B, 0xFFC2569B, 0xFF6B7F2A, 0xFF8A5A2B,
    0xFF2F6FDE, 0xFF13A38A, 0xFFF06F3C, 0xFFB8862D, 0xFF5D6168, 0xFFE25C8C, 0xFF3E8E41, 0xFF0B6E99,
).map { Color(it) }

@Composable
fun CategoriesScreen(vm: CategoriesViewModel = koinViewModel()) {
    val rows by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Category?>(null) }
    val removed = stringResource(R.string.category_removed)
    val undo = stringResource(R.string.undo)
    AppScaffold(
        topBar = { BackTopBar(stringResource(R.string.categories)) },
        floatingActionButton = { PrimaryFab(stringResource(R.string.new_category), Icons.Rounded.Add, {
            editing = Category(0, "", CategoryPalette[rows.size % CategoryPalette.size].toArgb(), rows.size)
        }) },
    ) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 120.dp)) {
            item { Text(stringResource(R.string.categories_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.sm)) }
            itemsIndexed(rows, key = { _, r -> r.category.id }) { i, row ->
                Row(Modifier.animateItem().fillMaxWidth().clickable { editing = row.category }.padding(start = Spacing.gutter, end = Spacing.sm, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color(row.category.color)))
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(row.category.name, style = MaterialTheme.typography.bodyLarge)
                        Row { Text(stringResource(R.string.this_month) + "  ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(row.thisMonth, style = AmountStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    IconButton({ vm.move(i, -1) }, enabled = i > 0) { Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.move_up)) }
                    IconButton({ vm.move(i, 1) }, enabled = i < rows.lastIndex) { Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.move_down)) }
                }
            }
        }
    }
    editing?.let { c ->
        CategoryDialog(c, onDismiss = { editing = null }, onDelete = if (c.id != 0L) ({ vm.archive(c, removed, undo); editing = null }) else null) {
            vm.save(it); editing = null
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryDialog(category: Category, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (Category) -> Unit) {
    var name by remember { mutableStateOf(category.name) }
    var color by remember { mutableStateOf(Color(category.color)) }
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(category.color, it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (category.id == 0L) R.string.new_category else R.string.edit_category)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.name)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    leadingIcon = { Box(Modifier.size(18.dp).clip(CircleShape).background(color)) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryPalette.forEach { swatch ->
                        val selected = swatch.toArgb() == color.toArgb()
                        Box(Modifier.size(36.dp).clip(CircleShape).background(swatch)
                            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { color = swatch }, contentAlignment = Alignment.Center) {
                            if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Text(stringResource(R.string.custom_colour), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(hue, { hue = it; color = Color(android.graphics.Color.HSVToColor(floatArrayOf(it, 0.7f, 0.78f))) }, valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color))
                Spacer(Modifier.height(0.dp))
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(category.copy(name = name.trim(), color = color.toArgb())) }) { Text(stringResource(R.string.save)) } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onDelete) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
                TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        },
    )
}
