package com.tantalum.onefinance.feature.entry

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.app.UndoMessage
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.CategoryDot
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.time.Formats
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.feature.common.FormSheet
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The one entry editor for expenses, incomes and transfers on any account (wallet or bank).
 * Opens with the amount focused so an entry takes two taps: amount, Save.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionSheet(request: EntryRequest, onDismiss: () -> Unit) {
    // One view model per opening. Owned by the screen, it would come back with the last typed amount for the same request.
    val owner = rememberViewModelStoreOwner()
    val vm: TransactionEditorViewModel = koinViewModel(viewModelStoreOwner = owner) { parametersOf(request) }
    val state by vm.state.collectAsStateWithLifecycle()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val undoBus: UndoBus = koinInject()
    val txRepo: TransactionRepository = koinInject()
    val deletedText = stringResource(R.string.entry_deleted)
    val undoText = stringResource(R.string.undo)

    fun close() = scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }

    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                EntryEvent.Saved -> Unit // the new row sliding into the list is the confirmation
                is EntryEvent.Deleted -> undoBus.post(UndoMessage(deletedText, undoText) { txRepo.restore(e.rows) })
            }
            close()
        }
    }

    FormSheet(onDismiss, Modifier.animateContentSize(Motion.standard()), sheet, Arrangement.Top) {
        if (!state.lockKind) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val kinds = buildList { add(EntryKind.EXPENSE); add(EntryKind.INCOME); if (state.canTransfer) add(EntryKind.TRANSFER) }
                kinds.forEachIndexed { i, kind ->
                    SegmentedButton(
                        selected = state.kind == kind, onClick = { vm.setKind(kind) },
                        shape = SegmentedButtonDefaults.itemShape(i, kinds.size),
                    ) { Text(stringResource(kind.label())) }
                }
            }
        } else {
            Text(stringResource(if (state.isEdit) R.string.edit_entry else state.title ?: state.kind.label()), style = MaterialTheme.typography.titleLarge)
        }

        AmountInput(
            text = state.amountText, onText = vm::setAmount, error = state.error == EntryError.AMOUNT,
            kindColor = when (state.kind) {
                EntryKind.EXPENSE -> FinanceTheme.colors.expense
                EntryKind.INCOME -> FinanceTheme.colors.income
                EntryKind.TRANSFER -> MaterialTheme.colorScheme.primary
            },
            autoFocus = !state.isEdit,
        )
        AnimatedVisibility(state.error != null && state.error != EntryError.AMOUNT) {
            Text(
                stringResource(when (state.error) {
                    EntryError.INSUFFICIENT -> R.string.error_insufficient
                    EntryError.SAME_ACCOUNT -> R.string.error_same_account
                    EntryError.NO_TARGET -> R.string.error_pick_account
                    else -> R.string.error_amount
                }),
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm), textAlign = TextAlign.Center,
            )
        }

        OutlinedTextField(
            value = state.description, onValueChange = vm::setDescription, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.description)) }, singleLine = true, shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.save() }),
        )
        val suggestions = state.matchingSuggestions
        AnimatedVisibility(suggestions.isNotEmpty(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            LazyRow(Modifier.padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(suggestions, key = { it }) { s ->
                    SuggestionChip(onClick = { vm.setDescription(s) }, label = { Text(s, maxLines = 1) })
                }
            }
        }

        Spacer(Modifier.height(Spacing.lg))
        if (state.kind == EntryKind.EXPENSE && state.categories.isNotEmpty()) {
            Label(stringResource(R.string.category))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                state.categories.forEach { c ->
                    val color = Color(c.color)
                    FilterChip(
                        selected = state.categoryId == c.id, onClick = { vm.setCategory(c.id) },
                        label = { Text(c.name) }, leadingIcon = { CategoryDot(color) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = color.copy(alpha = 0.22f)),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.lg))
        }

        val showFrom = !state.lockFrom && !(state.isEdit && state.kind != EntryKind.TRANSFER)
        val showTo = state.kind == EntryKind.TRANSFER && !state.lockTo
        if (state.accounts.size > 1 && (showFrom || showTo)) {
            if (showFrom) {
                Label(stringResource(when (state.kind) { EntryKind.INCOME -> R.string.to_account; else -> R.string.from_account }))
                AccountChips(state.accounts, state.fromId) { vm.setFrom(it) }
            }
            if (showTo) {
                Spacer(Modifier.height(Spacing.md))
                Label(stringResource(R.string.to_account))
                AccountChips(state.accounts.filter { it.id != state.fromId }, state.toId) { vm.setTo(it) }
            }
            Spacer(Modifier.height(Spacing.lg))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            DateChip(state.date, vm::setDate)
            Spacer(Modifier.weight(1f))
            if (state.isEdit) {
                TextButton(onClick = vm::delete) {
                    Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        Button(onClick = vm::save, modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.medium) {
            Text(stringResource(if (state.isEdit) R.string.save_changes else when (state.kind) {
                EntryKind.EXPENSE -> R.string.add_expense
                EntryKind.INCOME -> R.string.add_income
                EntryKind.TRANSFER -> R.string.transfer_money
            }))
        }
    }
}

fun EntryKind.label(): Int = when (this) {
    EntryKind.EXPENSE -> R.string.expense
    EntryKind.INCOME -> R.string.income
    EntryKind.TRANSFER -> R.string.transfer
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = Spacing.sm))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountChips(accounts: List<com.tantalum.onefinance.domain.model.Account>, selected: Long?, onSelect: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        accounts.forEach { a ->
            FilterChip(selected = selected == a.id, onClick = { onSelect(a.id) }, label = { Text(a.name) })
        }
    }
}

/** Large mono amount field with the currency symbol; shakes on invalid input (motion: error shake). */
@Composable
private fun AmountInput(text: String, onText: (String) -> Unit, error: Boolean, kindColor: Color, autoFocus: Boolean) {
    val focus = remember { FocusRequester() }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(autoFocus) { if (autoFocus) focus.requestFocus() }
    LaunchedEffect(error) {
        if (error) for (x in listOf(-12f, 10f, -6f, 3f, 0f)) shake.animateTo(x, androidx.compose.animation.core.tween(70))
    }
    // It is focused while the sheet and keyboard are still opening, so keep it in view as the keyboard rises (matters in landscape).
    val intoView = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboard) {
        if (focused && keyboard > 0) {
            withFrameNanos { } // after this keyboard step has been laid out
            intoView.bringIntoView()
        }
    }
    val symbol = LocalMoneyFormatter.current.symbol
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.xl).graphicsLayer { translationX = shake.value },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (symbol.isNotEmpty()) Text(symbol, style = AmountStyles.large, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        BasicTextField(
            value = text, onValueChange = onText, singleLine = true,
            textStyle = AmountStyles.hero.copy(color = if (error) MaterialTheme.colorScheme.error else kindColor, textAlign = TextAlign.Start),
            cursorBrush = SolidColor(kindColor),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.bringIntoViewRequester(intoView).focusRequester(focus).onFocusChanged { focused = it.isFocused }.width(androidx.compose.foundation.layout.IntrinsicSize.Min),
            decorationBox = { inner ->
                if (text.isEmpty()) Text("0", style = AmountStyles.hero, color = MaterialTheme.colorScheme.outline)
                inner()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateChip(date: LocalDate, onDate: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val label = when (date) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> Formats.formatDate(date)
    }
    FilterChip(selected = date != today, onClick = { open = true }, label = { Text(label) },
        leadingIcon = { Icon(Icons.Rounded.CalendarToday, null, Modifier.size(18.dp)) })
    if (open) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { onDate(java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) } },
        ) { DatePicker(pickerState) }
    }
}

