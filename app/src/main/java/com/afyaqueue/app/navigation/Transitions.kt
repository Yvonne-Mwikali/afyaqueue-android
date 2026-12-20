package com.afyaqueue.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import com.afyaqueue.app.ui.theme.Motion

/*
 * Screen motion (reference: native-stack pushes and the motion.ts tokens).
 * Pushes and pops use a short shared-axis slide with a fade — screens move
 * a tenth of the width, never the full width — on the standard decelerating
 * curve. Switching between tabs is a quick cross-fade, so nothing snaps.
 */

private const val PUSH_SHIFT = 10
private const val PUSH_DURATION = 320
/**
 * Tab switches fade through: the old screen fades out quickly, then the new
 * one fades in, so two half-transparent screens never overlap (which reads
 * as a muddy flash). Alpha only: nothing relayouts while it runs.
 */
private const val TAB_OUT = 90
private const val TAB_IN = 210
private val tabIn = fadeIn(tween(TAB_IN, delayMillis = TAB_OUT, easing = Motion.standard))
private val tabOut = fadeOut(tween(TAB_OUT, easing = Motion.exit))

/** Transitions for an area's NavHost; [tabs] are the routes on the bar. */
class AreaTransitions(private val tabs: Set<String>) {
    private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
        initialState.destination.route in tabs && targetState.destination.route in tabs

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (betweenTabs()) tabIn
        else slideInHorizontally(tween(PUSH_DURATION, easing = Motion.standard)) { it / PUSH_SHIFT } +
            fadeIn(tween(PUSH_DURATION, easing = Motion.standard))
    }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (betweenTabs()) tabOut
        else slideOutHorizontally(tween(PUSH_DURATION, easing = Motion.standard)) { -it / PUSH_SHIFT } +
            fadeOut(tween(Motion.FAST, easing = Motion.exit))
    }
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (betweenTabs()) tabIn
        else slideInHorizontally(tween(PUSH_DURATION, easing = Motion.standard)) { -it / PUSH_SHIFT } +
            fadeIn(tween(PUSH_DURATION, easing = Motion.standard))
    }
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (betweenTabs()) tabOut
        else slideOutHorizontally(tween(PUSH_DURATION, easing = Motion.standard)) { it / PUSH_SHIFT } +
            fadeOut(tween(Motion.FAST, easing = Motion.exit))
    }
}
