package com.tantalum.onefinance.feature.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.tantalum.onefinance.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.FinanceTheme
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.rememberReducedMotion

/*
 * Onboarding illustrations, drawn in Compose. Motion personality here is "Playful": springs with a
 * little overshoot, a slow ambient float, and parallax from the pager offset ([shift], -1..1).
 * Each scene has a primary action, a secondary layer and an ambient layer (motion-design skill).
 */

/** Plays an entrance once when the page becomes current. */
@Composable
private fun rememberEntrance(active: Boolean, count: Int): List<Animatable<Float, *>> {
    val reduced = rememberReducedMotion()
    val anims = remember { List(count) { Animatable(if (reduced) 1f else 0f) } }
    LaunchedEffect(active) {
        if (active && !reduced) anims.forEachIndexed { i, a ->
            launch { delay(i * 90L); a.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow)) }
        }
    }
    return anims
}


@Composable
private fun ambientFloat(): Float {
    if (rememberReducedMotion()) return 0f
    val t = rememberInfiniteTransition(label = "float")
    val v by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(2600, easing = Motion.Standard), RepeatMode.Reverse), label = "f")
    return v
}

private fun Modifier.pop(a: Float, shift: Float, depth: Float) = graphicsLayer {
    alpha = a.coerceIn(0f, 1f)
    scaleX = 0.6f + 0.4f * a; scaleY = 0.6f + 0.4f * a
    translationX = shift * depth * 120f
    translationY = (1f - a) * 40f
}

@Composable
fun WalletScene(active: Boolean, shift: Float) {
    val a = rememberEntrance(active, 3)
    val float = ambientFloat()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Glow(MaterialTheme.colorScheme.primary, 220.dp, shift)
        // Secondary layer: two accounts fanned out behind, drifting against the wallet (counter-motion).
        Card(Modifier.offset(x = (-64).dp, y = (-78).dp).pop(a[1].value, shift, 0.5f).graphicsLayer { translationY += float * 6f; rotationZ = -9f },
            MaterialTheme.colorScheme.surfaceContainerHighest, Icons.Rounded.AccountBalance, stringResource(R.string.bank_account), MaterialTheme.colorScheme.onSurface)
        Card(Modifier.offset(x = 70.dp, y = (-46).dp).pop(a[2].value, shift, 0.8f).graphicsLayer { translationY -= float * 5f; rotationZ = 8f },
            MaterialTheme.colorScheme.secondaryContainer, Icons.Rounded.AccountBalance, stringResource(R.string.ill_savings), MaterialTheme.colorScheme.onSecondaryContainer)
        // Primary: the wallet, in front.
        Card(Modifier.offset(y = 52.dp).pop(a[0].value, shift, 0.2f), MaterialTheme.colorScheme.primary, Icons.Rounded.AccountBalanceWallet,
            stringResource(R.string.wallet), MaterialTheme.colorScheme.onPrimary, big = true)
    }
}

@Composable
private fun Card(modifier: Modifier, color: Color, icon: ImageVector, label: String, content: Color, big: Boolean = false) {
    Surface(modifier.size(if (big) 200.dp else 150.dp, if (big) 124.dp else 92.dp), shape = RoundedCornerShape(22.dp), color = color, shadowElevation = 6.dp) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, null, tint = content)
            Spacer(Modifier.weight(1f))
            Text(label, color = content.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
            Box(Modifier.width(if (big) 110.dp else 70.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(content.copy(alpha = 0.35f)))
        }
    }
}

@Composable
fun TwoTapScene(active: Boolean, shift: Float) {
    val a = rememberEntrance(active, 4)
    val float = ambientFloat()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Glow(FinanceTheme.colors.expense, 200.dp, shift)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("1 250.00", style = AmountStyles.hero, color = FinanceTheme.colors.expense, modifier = Modifier.pop(a[0].value, shift, 0.3f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.pop(a[1].value, shift, 0.5f)) {
                listOf(stringResource(R.string.ill_food), stringResource(R.string.ill_transport), stringResource(R.string.bills)).forEachIndexed { i, t ->
                    Surface(shape = RoundedCornerShape(50), color = if (i == 0) FinanceTheme.colors.expenseContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Text(t, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Surface(Modifier.pop(a[2].value, shift, 0.7f).graphicsLayer { translationY += float * 4f }, shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary, shadowElevation = 8.dp) {
                Row(Modifier.padding(horizontal = 28.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.save), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
fun QuickScene(active: Boolean, shift: Float) {
    val a = rememberEntrance(active, 4)
    val float = ambientFloat()
    val chips = listOf(stringResource(R.string.ill_tea) + " · 80", stringResource(R.string.ill_bus) + " · 45", stringResource(R.string.ill_lunch) + " · 650", stringResource(R.string.ill_parking) + " · 100")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Glow(FinanceTheme.colors.income, 200.dp, shift)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            chips.forEachIndexed { i, c ->
                Surface(Modifier.pop(a[i].value, shift, 0.3f + i * 0.15f).graphicsLayer { translationX += (if (i % 2 == 0) 1 else -1) * (24f + float * 6f) },
                    shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(FinanceTheme.colors.chartPalette[i % FinanceTheme.colors.chartPalette.size]))
                        Spacer(Modifier.width(10.dp))
                        Text(c, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsScene(active: Boolean, shift: Float) {
    val a = rememberEntrance(active, 2)
    val palette = FinanceTheme.colors.chartPalette
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Glow(MaterialTheme.colorScheme.primary, 220.dp, shift)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Canvas(Modifier.size(140.dp).pop(a[0].value, shift, 0.3f)) {
                val s = 26.dp.toPx()
                val fr = listOf(0.4f, 0.25f, 0.2f, 0.15f)
                var start = -90f
                drawArc(track, 0f, 360f, false, Offset(s / 2, s / 2), Size(size.width - s, size.height - s), style = Stroke(s))
                fr.forEachIndexed { i, f ->
                    val sweep = 360f * f * a[0].value.coerceIn(0f, 1f)
                    drawArc(palette[i], start + 2, (sweep - 4).coerceAtLeast(0f), false, Offset(s / 2, s / 2), Size(size.width - s, size.height - s), style = Stroke(s))
                    start += sweep
                }
            }
            Row(Modifier.height(140.dp).pop(a[1].value, shift, 0.6f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.4f, 0.7f, 0.5f, 0.95f, 0.6f).forEachIndexed { i, h ->
                    Box(Modifier.width(16.dp).fillMaxHeightFraction(h * a[1].value.coerceIn(0f, 1f)).clip(RoundedCornerShape(8.dp))
                        .background(if (i == 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)))
                }
            }
        }
    }
}

private fun Modifier.fillMaxHeightFraction(f: Float) = this.then(Modifier.height((140 * f).dp))

@Composable
fun ToolsScene(active: Boolean, shift: Float) {
    val a = rememberEntrance(active, 4)
    val float = ambientFloat()
    val items = listOf(Icons.Rounded.ReceiptLong to MaterialTheme.colorScheme.primary, Icons.Rounded.ShoppingCart to FinanceTheme.colors.income,
        Icons.Rounded.Handshake to Color(0xFFE0A030), Icons.Rounded.ShowChart to FinanceTheme.colors.expense)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Glow(Color(0xFFE0A030), 200.dp, shift)
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items.chunked(2).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEachIndexed { c, (icon, tint) ->
                        val i = r * 2 + c
                        Surface(Modifier.size(108.dp).pop(a[i].value, shift, 0.3f + i * 0.12f).graphicsLayer { translationY += float * (if (i % 2 == 0) 5f else -5f) },
                            shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                    Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Ambient layer: a soft colour wash drifting against the pager (counter-motion). */
@Composable
private fun Glow(color: Color, size: Dp, shift: Float) {
    Canvas(Modifier.fillMaxWidth().height(size * 1.6f).graphicsLayer { translationX = -shift * 60f }) {
        drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(color.copy(alpha = 0.18f), Color.Transparent),
            center = center, radius = size.toPx()), radius = size.toPx())
    }
}

/**
 * Welcome back (upgrading users): their own numbers landing safely. A check badge pops in first,
 * then one tile per carried-over count, each on its own parallax depth, all floating gently.
 */
@Composable
fun CarriedOverScene(active: Boolean, shift: Float, stats: List<Pair<String, String>>) {
    val a = rememberEntrance(active, 1 + stats.size)
    val float = ambientFloat()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Glow(FinanceTheme.colors.income, 220.dp, shift)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Box(Modifier.pop(a[0].value, shift, 0.1f).graphicsLayer { translationY += float * 6f }) {
                com.tantalum.onefinance.core.designsystem.IconBadge(
                    Icons.Rounded.Check, FinanceTheme.colors.income, size = 88.dp,
                    container = FinanceTheme.colors.incomeContainer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.forEachIndexed { i, (value, label) ->
                    Surface(
                        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp,
                        modifier = Modifier.pop(a[i + 1].value, shift, 0.25f + 0.15f * i).graphicsLayer { translationY += float * (3f + i * 2f) },
                    ) {
                        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(value, style = AmountStyles.row)
                            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
