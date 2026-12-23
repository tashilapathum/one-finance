package com.tantalum.onefinance.feature.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.money.Money

/** Small dialog asking for one amount (set balance, add funds, budget...). */
@Composable
fun AmountDialog(
    title: String,
    initial: Money?,
    onDismiss: () -> Unit,
    onConfirm: (Money) -> Unit,
    message: String? = null,
    confirmLabel: String = stringResource(R.string.save),
    allowZero: Boolean = false,
) {
    val formatter = LocalMoneyFormatter.current
    var text by remember { mutableStateOf(initial?.let { formatter.formatForInput(it) }.orEmpty()) }
    val parsed = AmountParser.parse(text)
    val valid = parsed != null && (allowZero || !parsed.isZero)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (message != null) Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = text, onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' || c == '-' }.take(15) },
                    singleLine = true, textStyle = AmountStyles.large, prefix = { Text(formatter.symbol) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { parsed?.let(onConfirm) }) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
