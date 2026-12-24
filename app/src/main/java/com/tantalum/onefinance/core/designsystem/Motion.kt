package com.tantalum.onefinance.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

/**
 * Motion identity (motion-design skill): "Corporate" personality — calm and exact.
 * One signature curve for most motion, three durations, one entrance pattern (rise + fade).
 */
object Motion {
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Emphasized = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val Exit = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    const val QUICK = 150
    const val STANDARD = 300
    const val SLOW = 500
    const val STAGGER = 30
    const val STAGGER_MAX_ITEMS = 8

    fun <T> standard(duration: Int = STANDARD) = tween<T>(duration, easing = Standard)
    fun <T> enter(duration: Int = STANDARD, delay: Int = 0) = tween<T>(duration, delay, easing = Emphasized)
    fun <T> exit(duration: Int = QUICK) = tween<T>(duration, easing = Exit)
    /** Material fade-through for swapping sibling content (tabs inside a screen). */
    fun fadeThrough(): androidx.compose.animation.ContentTransform =
        (androidx.compose.animation.fadeIn(enter(STANDARD, 60)) + androidx.compose.animation.scaleIn(enter(STANDARD, 60), initialScale = 0.98f))
            .togetherWith(androidx.compose.animation.fadeOut(exit(90)))

    fun <T> pressSpring() = spring<T>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)
}

/** True when the user turned animations off in system settings. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Press feedback: shrink to 97% while pressed, spring back on release. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.97f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, Motion.pressSpring(), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}
