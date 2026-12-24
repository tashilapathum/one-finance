package com.tantalum.onefinance.app

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.tantalum.onefinance.core.designsystem.Motion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.reflect.KClass

/**
 * Screen-to-screen motion. One spatial model, a stack of cards, for every way of moving:
 *
 * - **Push** (open a screen): the new screen slides in from the end edge over the old one, which
 *   eases a quarter of the way back underneath (parallax).
 * - **Pop by key, button or toolbar arrow**: the exact reverse.
 * - **Back gesture** (predictive back): the top screen becomes a rounded card that follows the
 *   finger, settling at 90% scale, while the previous screen slides in underneath. Lift and the
 *   card carries on off the edge; cancel and it springs back into place.
 * - **Tab to tab**: fade-through, since tabs are siblings, not a stack.
 *
 * Nothing fades during a push or pop: every screen is opaque, so two layouts never blend.
 * Gesture transitions are *seeked* by the system's back progress, so they run linear (the system
 * already eases the progress) on one shared duration, keeping every part in step with the finger.
 */
internal object NavMotion {
    private const val PUSH_MS = 400
    private const val POP_MS = 350
    private const val GESTURE_MS = 400
    private const val PARALLAX = 0.25f
    private const val CARD_SCALE = 0.9f
    val CardCorner = 28.dp

    private fun isTabSwitch(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabTypes: List<KClass<*>>): Boolean {
        val from = s.initialState.destination
        val to = s.targetState.destination
        return tabTypes.any { from.hasRoute(it) } && tabTypes.any { to.hasRoute(it) }
    }

    // Push ------------------------------------------------------------------------------------

    fun enter(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabs: List<KClass<*>>): EnterTransition =
        if (isTabSwitch(s, tabs)) fadeThroughIn()
        else slideInHorizontally(tween(PUSH_MS, easing = Motion.Emphasized)) { it }

    fun exit(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabs: List<KClass<*>>): ExitTransition =
        if (isTabSwitch(s, tabs)) fadeThroughOut()
        else slideOutHorizontally(tween(PUSH_MS, easing = Motion.Emphasized)) { -(it * PARALLAX).toInt() }

    // Pop by key / button -----------------------------------------------------------------------

    fun popEnter(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabs: List<KClass<*>>): EnterTransition =
        if (isTabSwitch(s, tabs)) fadeThroughIn()
        else slideInHorizontally(tween(POP_MS, easing = Motion.Emphasized)) { -(it * PARALLAX).toInt() }

    fun popExit(s: AnimatedContentTransitionScope<NavBackStackEntry>, tabs: List<KClass<*>>): ExitTransition =
        if (isTabSwitch(s, tabs)) fadeThroughOut()
        else slideOutHorizontally(tween(POP_MS, easing = Motion.Emphasized)) { it }

    // Back gesture (seeked) ---------------------------------------------------------------------

    /** +1 when the card should travel right (swipe from the left edge), −1 for the right edge. */
    private fun lean(swipeEdge: Int) = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1 else 1

    fun gestureEnter(swipeEdge: Int): EnterTransition =
        slideInHorizontally(tween(GESTURE_MS, easing = LinearEasing)) { -lean(swipeEdge) * (it * PARALLAX).toInt() }

    fun gestureExit(swipeEdge: Int): ExitTransition =
        slideOutHorizontally(tween(GESTURE_MS, easing = LinearEasing)) { lean(swipeEdge) * it } +
            scaleOut(keyframes { durationMillis = GESTURE_MS; CARD_SCALE at GESTURE_MS / 4 using LinearEasing }, targetScale = CARD_SCALE)

    /** Corner of the card: 0 → [CardCorner] over the same first quarter as the scale. */
    fun cornerSpec() = keyframes<Dp> { durationMillis = GESTURE_MS; CardCorner at GESTURE_MS / 4 using LinearEasing }

    // Tabs ------------------------------------------------------------------------------------

    private fun fadeThroughIn() = fadeIn(Motion.enter(Motion.STANDARD, 60)) + scaleIn(Motion.enter(Motion.STANDARD, 60), initialScale = 0.98f)
    private fun fadeThroughOut() = fadeOut(Motion.exit(90))
}

private val idleGesture = MutableStateFlow<NavigationEventTransitionState>(NavigationEventTransitionState.Idle)

/**
 * Wraps every destination: an opaque page, so sliding screens never show through each other.
 * While the screen is leaving under a back gesture it is also clipped to a rounded, shadowed card
 * (its position and scale come from [NavMotion.gestureExit]).
 */
@Composable
internal fun AnimatedContentScope.NavScreen(content: @Composable () -> Unit) {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
    val gesture by (dispatcher?.transitionState ?: idleGesture).collectAsState()
    val leaving = transition.targetState == EnterExitState.PostExit
    // Latch: once a gesture starts on this leaving screen, keep the card shape until it settles,
    // even after the finger lifts (the gesture state returns to Idle before the card is gone).
    var underGesture by remember { mutableStateOf(false) }
    SideEffect { if (leaving && gesture is NavigationEventTransitionState.InProgress) underGesture = true }
    LaunchedEffect(transition.currentState, transition.targetState) {
        if (transition.currentState == transition.targetState) underGesture = false
    }
    val corner by transition.animateDp(transitionSpec = { NavMotion.cornerSpec() }, label = "card-corner") {
        if (it == EnterExitState.PostExit) NavMotion.CardCorner else 0.dp
    }
    val card = underGesture
    Box(
        Modifier
            .graphicsLayer {
                shape = if (card) RoundedCornerShape(corner) else RectangleShape
                clip = card
                shadowElevation = if (card) 12.dp.toPx() * (corner / NavMotion.CardCorner) else 0f
            }
            .background(MaterialTheme.colorScheme.background)
            // A hairline edge: shadows barely show on the dark theme, so the outline separates the card.
            .then(if (card) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f * (corner / NavMotion.CardCorner)), RoundedCornerShape(corner)) else Modifier),
    ) { content() }
}
