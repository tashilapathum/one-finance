package com.tantalum.onefinance.feature.tools

import com.tantalum.onefinance.feature.common.AppScaffold
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.pressScale
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.feature.common.BackTopBar
import com.tantalum.onefinance.feature.entry.EntryKind
import com.tantalum.onefinance.feature.entry.EntryRequest
import com.tantalum.onefinance.feature.entry.TransactionSheet
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Left-to-right with × ÷ before + −, on BigDecimal so 0.1 + 0.2 = 0.3. */
object Calc {
    fun evaluate(expr: String): BigDecimal? = runCatching {
        val tokens = Regex("""(\d+\.?\d*%?|[+\-−×÷])""").findAll(expr).map { it.value }.toList()
        if (tokens.isEmpty()) return null
        val values = mutableListOf<BigDecimal>()
        val ops = mutableListOf<Char>()
        var i = 0
        fun num(t: String) = if (t.endsWith("%")) BigDecimal(t.dropLast(1)).divide(BigDecimal(100)) else BigDecimal(t)
        values += num(tokens[i++])
        while (i < tokens.size - 1) {
            val op = tokens[i++][0]; val v = num(tokens[i++])
            when (op) {
                '×' -> values[values.lastIndex] = values.last().multiply(v)
                '÷' -> values[values.lastIndex] = values.last().divide(v, MathContext.DECIMAL64)
                else -> { ops += op; values += v }
            }
        }
        var result = values[0]
        ops.forEachIndexed { k, op -> result = if (op == '+') result.add(values[k + 1]) else result.subtract(values[k + 1]) }
        result.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
    }.getOrNull()
}

@Composable
fun CalculatorScreen() {
    var expr by rememberSaveable { mutableStateOf("") }
    var entry by remember { mutableStateOf<EntryRequest?>(null) }
    val haptic = LocalHapticFeedback.current
    val result = Calc.evaluate(expr)
    fun press(k: String) {
        haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        expr = when (k) {
            "C" -> ""
            "⌫" -> expr.dropLast(1)
            "=" -> result?.toPlainString() ?: expr
            "+", "−", "×", "÷" -> if (expr.isEmpty()) expr else (if (expr.last() in "+−×÷") expr.dropLast(1) else expr) + k
            "." -> if (expr.takeLastWhile { it.isDigit() || it == '.' }.contains('.')) expr else expr + if (expr.isEmpty() || expr.last() in "+−×÷") "0." else "."
            "%" -> if (expr.isNotEmpty() && expr.last().isDigit()) "$expr%" else expr
            else -> if (expr.length < 40) expr + k else expr
        }
    }
    AppScaffold(topBar = { BackTopBar(stringResource(R.string.calculator)) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().navigationBarsPadding().padding(Spacing.gutter)) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.End) {
                Text(expr.replace("−", " − ").replace("+", " + ").replace("×", " × ").replace("÷", " ÷ ").ifEmpty { "0" },
                    style = AmountStyles.large, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
                Text(result?.toPlainString() ?: " ", style = AmountStyles.hero.copy(fontSize = 52.sp), textAlign = TextAlign.End, maxLines = 1)
                Spacer(Modifier.height(Spacing.md))
                FilledTonalButton(
                    enabled = result != null && result.signum() > 0,
                    onClick = { entry = EntryRequest(EntryKind.EXPENSE, amount = result?.let { Money.of(it) }) },
                ) { Text(stringResource(R.string.use_as_expense)) }
            }
            Spacer(Modifier.height(Spacing.lg))
            val rows = listOf(listOf("C", "⌫", "%", "÷"), listOf("7", "8", "9", "×"), listOf("4", "5", "6", "−"), listOf("1", "2", "3", "+"), listOf("00", "0", ".", "="))
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        val accent = k in "÷×−+="
                        Key(k, Modifier.weight(1f),
                            container = when { k == "=" -> MaterialTheme.colorScheme.primary; accent -> MaterialTheme.colorScheme.primaryContainer; k in "C⌫%" -> MaterialTheme.colorScheme.surfaceContainerHighest; else -> MaterialTheme.colorScheme.surfaceContainer },
                            content = when { k == "=" -> MaterialTheme.colorScheme.onPrimary; accent -> MaterialTheme.colorScheme.onPrimaryContainer; else -> MaterialTheme.colorScheme.onSurface },
                        ) { press(k) }
                    }
                }
            }
        }
    }
    entry?.let { TransactionSheet(it) { entry = null } }
}

@Composable
private fun Key(label: String, modifier: Modifier, container: Color, content: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(onClick = onClick, modifier = modifier.aspectRatio(1.45f).pressScale(interaction, 0.94f), shape = RoundedCornerShape(20.dp),
        color = container, contentColor = content, interactionSource = interaction) {
        Box(contentAlignment = Alignment.Center) { Text(label, style = AmountStyles.large) }
    }
}
