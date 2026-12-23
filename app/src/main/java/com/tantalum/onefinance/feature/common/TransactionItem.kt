package com.tantalum.onefinance.feature.common

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.AmountText
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.designsystem.readable
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.time.Formats
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.domain.model.Transaction

@Composable
fun Transaction.title(): String = when {
    description.isNotBlank() -> description
    type == TxType.TRANSFER && counterAccountName != null ->
        if (amount.isNegative) stringResource(R.string.transfer_to, counterAccountName) else stringResource(R.string.transfer_from, counterAccountName)
    type == TxType.ADJUSTMENT -> stringResource(R.string.balance_adjusted)
    category != null -> category.name
    type == TxType.INCOME -> stringResource(R.string.income)
    type == TxType.EXPENSE -> stringResource(R.string.expense)
    else -> stringResource(R.string.transfer)
}

@Composable
fun TransactionListItem(
    tx: Transaction,
    modifier: Modifier = Modifier,
    showAccount: Boolean = true,
    showDate: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val (icon, tint) = when (tx.type) {
        TxType.INCOME -> Icons.Rounded.ArrowDownward to FinanceTheme.colors.income
        TxType.TRANSFER -> Icons.Rounded.SwapHoriz to MaterialTheme.colorScheme.primary
        TxType.ADJUSTMENT -> Icons.Rounded.Tune to FinanceTheme.colors.transfer
        TxType.EXPENSE -> Icons.Rounded.ArrowUpward to FinanceTheme.colors.expense
    }
    val subtitle = buildList {
        tx.category?.let { add(it.name) }
        if (tx.type == TxType.TRANSFER && tx.counterAccountName != null) {
            add(if (tx.amount.isNegative) "${tx.accountName} → ${tx.counterAccountName}" else "${tx.counterAccountName} → ${tx.accountName}")
        } else if (showAccount && !tx.accountKindIsWallet()) add(tx.accountName)
        add(if (showDate) Formats.formatDateTime(tx.timestamp) else Formats.formatTime(tx.timestamp))
    }.joinToString(" · ")

    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.combinedClickable(onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.gutter, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val cat = tx.category
        if (tx.type == TxType.EXPENSE && cat != null) LetterBadge(cat.name, Color(cat.color)) else IconBadge(icon, tint)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(tx.title(), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(Spacing.sm))
        // In the global feed a transfer is neither in nor out; inside an account it is.
        val shown = if (tx.type == TxType.TRANSFER && showAccount) tx.amount.abs() else tx.amount
        AmountText(
            shown, style = AmountStyles.row, signed = tx.type != TxType.TRANSFER || !showAccount,
            colorize = tx.type == TxType.INCOME || tx.type == TxType.EXPENSE || tx.type == TxType.ADJUSTMENT,
        )
    }
}

private fun Transaction.accountKindIsWallet() = accountKind == com.tantalum.onefinance.data.db.AccountKind.WALLET

/** Category initial on a tinted tile: tells categories apart without a second icon set. */
@Composable
fun LetterBadge(name: String, color: Color, size: androidx.compose.ui.unit.Dp = 40.dp) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(size).clip(androidx.compose.foundation.shape.RoundedCornerShape(size / 3)).background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = color.readable())
    }
}
