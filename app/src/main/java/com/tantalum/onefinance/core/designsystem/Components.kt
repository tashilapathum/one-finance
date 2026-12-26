package com.tantalum.onefinance.core.designsystem

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.money.MoneyFormatter

val LocalMoneyFormatter = staticCompositionLocalOf { MoneyFormatter("") }

object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val gutter = 20.dp
    /** Clear space between an ad and anything tappable. */
    val adGap = 24.dp
}

@Composable
fun AmountText(
    money: Money,
    modifier: Modifier = Modifier,
    style: TextStyle = AmountStyles.row,
    signed: Boolean = false,
    colorize: Boolean = false,
    color: Color = Color.Unspecified,
    autoSize: Boolean = false,
) {
    val formatter = LocalMoneyFormatter.current
    val c = when {
        color != Color.Unspecified -> color
        colorize && money.isPositive -> FinanceTheme.colors.income
        colorize && money.isNegative -> FinanceTheme.colors.expense
        else -> MaterialTheme.colorScheme.onSurface
    }
    if (autoSize) {
        androidx.compose.foundation.text.BasicText(
            formatter.format(money, signed = signed), modifier, style = style.copy(color = c), maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = style.fontSize),
        )
    } else Text(formatter.format(money, signed = signed), modifier, style = style, color = c, maxLines = 1)
}

/**
 * Odometer-style amount: each character rolls vertically when it changes — up when the value grows,
 * down when it shrinks. Falls back to a plain text under reduced motion.
 */
@Composable
fun RollingAmount(
    money: Money,
    modifier: Modifier = Modifier,
    style: TextStyle = AmountStyles.hero,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val text = LocalMoneyFormatter.current.format(money)
    val reduced = rememberReducedMotion()
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        // Shrink the font so long balances fit on one line instead of clipping.
        // Digits roll one by one; everything else (currency symbols, separators) stays in whole runs so
        // scripts with combining marks (රු) are never split apart.
        val tokens = remember(text) { Regex("\\d|\\D+").findAll(text).map { it.value }.toList() }
        val natural = remember(tokens, style) { tokens.sumOf { measurer.measure(it, style).size.width } }
        val maxPx = constraints.maxWidth
        val fitted = if (natural > maxPx && maxPx > 0) style.copy(fontSize = style.fontSize * (maxPx.toFloat() / natural) * 0.97f) else style
        if (reduced) {
            Text(text, style = fitted, color = color, maxLines = 1)
            return@BoxWithConstraints
        }
        val last = remember { LastValue(money) }
        val up = money >= last.value
        androidx.compose.runtime.SideEffect { last.value = money }
        Row(Modifier.semantics(mergeDescendants = true) { contentDescription = text }) {
            tokens.forEachIndexed { i, ch ->
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val dir = if (up) 1 else -1
                        (slideInVertically(Motion.enter(Motion.SLOW, i * 12)) { it * dir } + fadeIn(Motion.enter(Motion.SLOW, i * 12)))
                            .togetherWith(slideOutVertically(Motion.exit(Motion.STANDARD)) { -it * dir } + fadeOut(Motion.exit(Motion.QUICK)))
                    },
                    label = "digit",
                ) { c -> Text(c, style = fitted, color = color, maxLines = 1, softWrap = false) }
            }
        }
    }
}

private class LastValue(var value: Money)

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentPadding: PaddingValues = PaddingValues(Spacing.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val clickable = if (onClick != null || onLongClick != null) {
        Modifier
            .pressScale(interaction, 0.985f)
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(interaction, indication = androidx.compose.material3.ripple(), onClick = { onClick?.invoke() }, onLongClick = onLongClick)
    } else Modifier
    Surface(modifier = modifier.then(clickable), shape = MaterialTheme.shapes.medium, color = color) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = Spacing.sm, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun CategoryDot(color: Color, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

/** Round icon badge used at the start of list rows. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 40.dp, container: Color = tint.copy(alpha = 0.14f)) {
    Box(modifier.size(size).clip(RoundedCornerShape(size / 3)).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Spacing.xxl, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, MaterialTheme.colorScheme.primary, size = 64.dp)
        Spacer(Modifier.height(Spacing.lg))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Spacing.sm))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Spacing.lg))
            androidx.compose.material3.FilledTonalButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** Entrance used everywhere: rise 16dp + fade, staggered by list position (capped). */
@Composable
fun Modifier.enterOnce(index: Int = 0, key: Any? = Unit): Modifier {
    val reduced = rememberReducedMotion()
    val progress = remember(key) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(key) {
        if (!reduced) progress.animateTo(1f, Motion.enter(Motion.STANDARD, index.coerceAtMost(Motion.STAGGER_MAX_ITEMS) * Motion.STAGGER))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 16.dp.toPx()
    }
}

data class SpeedDialAction(val label: String, val icon: ImageVector, val tint: Color, val onClick: () -> Unit)

/** Speed-dial FAB: a scrim fades in behind actions that rise in sequence; the main icon turns 45°. */
@Composable
fun SpeedDial(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: List<SpeedDialAction>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, Motion.standard(), label = "fab-rot")
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        actions.forEachIndexed { i, action ->
            val order = actions.size - 1 - i
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(Motion.enter(Motion.STANDARD, order * 40)) + slideInVertically(Motion.enter(Motion.STANDARD, order * 40)) { it / 2 } +
                    scaleIn(Motion.enter(Motion.STANDARD, order * 40), initialScale = 0.8f),
                exit = fadeOut(Motion.exit()) + scaleOut(Motion.exit(), targetScale = 0.8f),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(onClick = { onExpandedChange(false); action.onClick() }, shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 2.dp) {
                        Text(action.label, Modifier.padding(horizontal = Spacing.md, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.width(Spacing.md))
                    SmallFloatingActionButton(
                        onClick = { onExpandedChange(false); action.onClick() },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = action.tint,
                        modifier = Modifier.padding(end = 4.dp),
                    ) { Icon(action.icon, contentDescription = action.label) }
                }
            }
        }
        FloatingActionButton(
            onClick = { onExpandedChange(!expanded) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(20.dp),
        ) { Icon(Icons.Rounded.Add, contentDescription, Modifier.rotate(rotation)) }
    }
}

/** Dimming layer behind an open speed dial; tap to close. */
@Composable
fun Scrim(visible: Boolean, onDismiss: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(Motion.standard()), exit = fadeOut(Motion.exit())) {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
        )
    }
}

@Composable
fun PrimaryFab(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, expanded: Boolean = true) {
    ExtendedFloatingActionButton(
        onClick = onClick, expanded = expanded, icon = { Icon(icon, null) }, text = { Text(label) },
        containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(20.dp), modifier = modifier,
    )
}

@Composable
fun KeyValueRow(label: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        value()
    }
}

/**
 * Swipe state that is *not* saveable: a deleted row restored by Undo comes back with the same key,
 * and a restored "dismissed" state would delete it again.
 */
@Composable
fun rememberFreshSwipeState(): androidx.compose.material3.SwipeToDismissBoxState {
    return remember {
        androidx.compose.material3.SwipeToDismissBoxState(
            androidx.compose.material3.SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f },
        )
    }
}

/** Red delete layer behind a swiped row, drawn only where the row has moved away, so rows can be transparent. */
@Composable
fun SwipeDeleteBackground(state: androidx.compose.material3.SwipeToDismissBoxState) {
    Box(
        Modifier.fillMaxSize().drawWithContent {
            // requireOffset() throws until the row has been laid out; nothing is uncovered then.
            val offset = runCatching { state.requireOffset() }.getOrDefault(0f)
            if (offset < 0f) clipRect(left = size.width + offset) { this@drawWithContent.drawContent() }
        }.background(FinanceTheme.colors.expenseContainer).padding(horizontal = Spacing.gutter),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Icon(Icons.Rounded.DeleteOutline, androidx.compose.ui.res.stringResource(com.tantalum.onefinance.R.string.delete), tint = FinanceTheme.colors.expense)
    }
}

/** The UI locale, observed so per-app language changes recompose. */
@Composable
fun currentLocale(): java.util.Locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
