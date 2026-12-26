package com.tantalum.onefinance.feature.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

private val TopFade = 16.dp
private val BottomFade = 24.dp

/**
 * Scaffold for every screen: transparent, so the app backdrop shows through, with content that
 * dissolves before it reaches the (also transparent) bars. FABs and bars are never faded.
 */
@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier, topBar = topBar, bottomBar = bottomBar ?: {}, floatingActionButton = floatingActionButton,
        containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground,
    ) { padding ->
        val top = padding.calculateTopPadding()
        val bottom = padding.calculateBottomPadding()
        val fade = if (bottomBar != null) {
            Modifier.fadeEdges(topHidden = (top - TopFade).coerceAtLeast(0.dp), topFade = TopFade, bottomHidden = bottom, bottomFade = BottomFade)
        } else {
            Modifier.fadeEdges(topHidden = (top - TopFade).coerceAtLeast(0.dp), topFade = TopFade, bottomFade = bottom.coerceAtLeast(BottomFade))
        }
        Box(Modifier.fillMaxSize().then(fade)) { content(padding) }
    }
}

/** Fades content to nothing at the top and bottom: fully hidden for the `Hidden` part, then a ramp. */
fun Modifier.fadeEdges(topHidden: Dp = 0.dp, topFade: Dp = 0.dp, bottomHidden: Dp = 0.dp, bottomFade: Dp = 0.dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val topStart = topHidden.toPx()
        val topEnd = topStart + topFade.toPx()
        if (topEnd > 0f) drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), topStart, topEnd.coerceAtLeast(topStart + 1f)),
            size = Size(size.width, topEnd), blendMode = BlendMode.DstIn,
        )
        val bottomEnd = size.height - bottomHidden.toPx()
        val bottomStart = bottomEnd - bottomFade.toPx()
        if (bottomStart < size.height) drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Transparent), bottomStart, bottomEnd.coerceAtLeast(bottomStart + 1f)),
            topLeft = Offset(0f, bottomStart), size = Size(size.width, size.height - bottomStart), blendMode = BlendMode.DstIn,
        )
    }
