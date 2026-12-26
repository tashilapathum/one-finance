package com.tantalum.onefinance.feature.reports

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.rememberReducedMotion
import com.tantalum.onefinance.core.money.Money

/** Bars grow from the baseline with a short left-to-right wave (motion: data wave, 30ms stagger). */
@Composable
fun BarChart(
    values: List<Money>,
    color: Color,
    track: Color,
    highlight: Int?,
    highlightColor: Color,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
) {
    val reduced = rememberReducedMotion()
    val progress = remember(values) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(values) { if (!reduced) progress.animateTo(1f, Motion.enter(Motion.SLOW + 200)) }
    val max = (values.maxOfOrNull { it.minor } ?: 0L).coerceAtLeast(1L)
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        val n = values.size.coerceAtLeast(1)
        val gap = (size.width / n) * 0.28f
        val barW = (size.width - gap * (n - 1)) / n
        val radius = CornerRadius(barW.coerceAtMost(12.dp.toPx()) / 2)
        values.forEachIndexed { i, v ->
            val x = i * (barW + gap)
            drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), radius)
            val local = ((progress.value * (n + 6) - i) / 6f).coerceIn(0f, 1f)
            val h = size.height * (v.minor.toFloat() / max) * local
            if (h > 0f) drawRoundRect(if (i == highlight) highlightColor else color, Offset(x, size.height - h), Size(barW, h), radius)
        }
    }
}

data class DonutSlice(val fraction: Float, val color: Color)

/** Category donut; slices sweep in clockwise. */
@Composable
fun Donut(slices: List<DonutSlice>, track: Color, modifier: Modifier = Modifier, size: Dp = 148.dp, stroke: Dp = 22.dp) {
    val reduced = rememberReducedMotion()
    val sweep = remember(slices) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(slices) { if (!reduced) sweep.animateTo(1f, Motion.enter(Motion.SLOW + 300)) }
    Canvas(modifier.size(size)) {
        val s = stroke.toPx()
        val arcSize = Size(this.size.width - s, this.size.height - s)
        val topLeft = Offset(s / 2, s / 2)
        drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(s))
        var start = -90f
        val gapDeg = if (slices.size > 1) 2.5f else 0f
        slices.forEach { slice ->
            val full = 360f * slice.fraction
            val visible = (full * sweep.value - gapDeg).coerceAtLeast(0f)
            if (visible > 0f) drawArc(slice.color, start + gapDeg / 2, visible, false, topLeft, arcSize, style = Stroke(s, cap = StrokeCap.Butt))
            start += full * sweep.value
        }
    }
}
