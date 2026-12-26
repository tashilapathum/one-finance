package com.tantalum.onefinance.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

private const val GLOW_LIGHT = 0.34f
private const val GLOW_DARK = 0.62f
private val GlowRadius = 500.dp
/** Glow centres sit 30% of the height off-screen, but never closer than this, so short windows are not flooded. */
private val MinGlowOffset = 270.dp

/** Size of the window-wide backdrop, so [backdropSlice] can line up with it. */
private class BackdropState { var size by mutableStateOf(Size.Zero) }

private val LocalBackdrop = staticCompositionLocalOf { BackdropState() }

/**
 * The app background: two soft brand-coloured glows, top right and bottom left, as in 1.x.
 * Everything above it (screens, bars) is transparent, so it stays still while screens change.
 */
@Composable
fun AppBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val state = remember { BackdropState() }
    val base = MaterialTheme.colorScheme.background
    val glow = glowColor()
    CompositionLocalProvider(LocalBackdrop provides state, LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(modifier.fillMaxSize().onSizeChanged { state.size = it.toSize() }.drawBehind { drawGlows(base, glow, size, Offset.Zero) }, content = content)
    }
}

/**
 * Paints the piece of [AppBackdrop] that lies behind this element. For pinned headers: rows
 * scrolling beneath are hidden, yet the header looks transparent.
 */
@Composable
fun Modifier.backdropSlice(): Modifier {
    val state = LocalBackdrop.current
    val base = MaterialTheme.colorScheme.background
    val glow = glowColor()
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin = it.positionInRoot() }.drawBehind { drawGlows(base, glow, state.size, origin) }
}

/** The mid-tone brand colour in both themes; blended by luminance so a theme change cross-fades. */
@Composable
private fun glowColor(): Color {
    val scheme = MaterialTheme.colorScheme
    val light = scheme.background.luminance().coerceIn(0f, 1f)
    return lerp(scheme.inversePrimary, scheme.primary, light).copy(alpha = GLOW_DARK + (GLOW_LIGHT - GLOW_DARK) * light)
}

private fun DrawScope.drawGlows(base: Color, glow: Color, window: Size, origin: Offset) {
    drawRect(base)
    val radius = GlowRadius.toPx()
    val outside = maxOf(window.height * 0.3f, MinGlowOffset.toPx())
    for (center in listOf(Offset(window.width * 0.8f, -outside), Offset(window.width * 0.2f, window.height + outside))) {
        drawRect(
            Brush.radialGradient(
                0f to glow, 0.5f to glow.copy(alpha = glow.alpha * 0.6f), 0.8f to glow.copy(alpha = glow.alpha * 0.16f), 1f to glow.copy(alpha = 0f),
                center = center - origin, radius = radius,
            ),
        )
    }
}

/** Selected-tab pill: in light, a tint that darkens whatever is behind it, so it stays visible on the glow. */
val navIndicatorColor: Color
    @Composable get() = with(MaterialTheme.colorScheme) { if (background.luminance() < 0.5f) primaryContainer else primary.copy(alpha = 0.16f) }
