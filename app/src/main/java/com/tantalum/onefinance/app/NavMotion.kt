package com.tantalum.onefinance.app

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import com.tantalum.onefinance.core.designsystem.Motion
import kotlin.reflect.KClass

/**
 * Screen-to-screen motion, kept quiet: a short horizontal shift with a fade (Material shared
 * axis X), the same for opening a screen, going back with a key or button, and the back gesture.
 *
 * - **Push**: the new screen shifts in a little from the end edge and fades up; the old one
 *   drifts back and fades.
 * - **Pop** (key, button, toolbar arrow): the reverse.
 * - **Back gesture**: the same pop, driven by the finger. The leaving screen fades out over the
 *   first third of the swipe and the previous one fades in after it, so the two never blend.
 * - **Tab to tab**: fade-through, since tabs are siblings.
 */
internal object NavMotion {
    private const val GESTURE_MS = 300

    private fun isTabSwitch(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabTypes: List<KClass<*>>): Boolean {
        val from = s.initialState.destination
        val to = s.targetState.destination
        return tabTypes.any { from.hasRoute(it) } && tabTypes.any { to.hasRoute(it) }
    }

    fun enter(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabs: List<KClass<*>>): EnterTransition =
        if (isTabSwitch(s, tabs)) fadeThroughIn()
        else slideInHorizontally(Motion.enter(Motion.STANDARD)) { (it * 0.08f).toInt() } + fadeIn(Motion.enter(Motion.STANDARD, 60))

    fun exit(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabs: List<KClass<*>>): ExitTransition =
        if (isTabSwitch(s, tabs)) fadeThroughOut()
        else slideOutHorizontally(Motion.standard(Motion.STANDARD)) { -(it * 0.04f).toInt() } + fadeOut(Motion.exit(90))

    fun popEnter(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabs: List<KClass<*>>): EnterTransition =
        if (isTabSwitch(s, tabs)) fadeThroughIn()
        else slideInHorizontally(Motion.enter(Motion.STANDARD)) { -(it * 0.04f).toInt() } + fadeIn(Motion.enter(Motion.STANDARD, 60))

    fun popExit(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabs: List<KClass<*>>): ExitTransition =
        if (isTabSwitch(s, tabs)) fadeThroughOut()
        else slideOutHorizontally(Motion.standard(Motion.STANDARD)) { (it * 0.08f).toInt() } + fadeOut(Motion.exit(90))

    /* Back gesture: seeked by the system's (already eased) progress, so linear on one duration. */

    fun gestureEnter(): EnterTransition =
        slideInHorizontally(tween(GESTURE_MS, easing = LinearEasing)) { -(it * 0.04f).toInt() } +
            fadeIn(keyframes { durationMillis = GESTURE_MS; 0f at GESTURE_MS / 3 using LinearEasing })

    fun gestureExit(): ExitTransition =
        slideOutHorizontally(tween(GESTURE_MS, easing = LinearEasing)) { (it * 0.08f).toInt() } +
            fadeOut(keyframes { durationMillis = GESTURE_MS; 0f at GESTURE_MS / 3 using LinearEasing })

    private fun fadeThroughIn() = fadeIn(Motion.enter(Motion.STANDARD, 60)) + scaleIn(Motion.enter(Motion.STANDARD, 60), initialScale = 0.98f)
    private fun fadeThroughOut() = fadeOut(Motion.exit(90))
}
