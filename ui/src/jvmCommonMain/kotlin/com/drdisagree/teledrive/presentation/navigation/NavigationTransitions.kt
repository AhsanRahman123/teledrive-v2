package com.drdisagree.teledrive.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute

object NavigationTransitions {

    // No fade/overlap surfaces (2.1.5 ghosting verdict, every
    // surface: Settings scroll, chips, audio, image, HTML,
    // Files/widget, PDF, archives/Gallery/viewer switches —
    // settled frames clean, transition frames double/smear/
    // split). Slide+fade kept the old and new surfaces composed
    // together for 200-400 ms; on his PC that overlap IS the
    // ghosting. Old leaves, new lands, in one frame. The API
    // stays so call sites keep their shape.
    fun sharedAxisEnter(forward: Boolean): EnterTransition =
        EnterTransition.None

    fun sharedAxisExit(forward: Boolean): ExitTransition =
        ExitTransition.None

    fun fadeThroughEnter(): EnterTransition = EnterTransition.None

    fun fadeThroughExit(): ExitTransition = ExitTransition.None

    fun tabEnterVertical(forward: Boolean): EnterTransition =
        EnterTransition.None

    fun tabExitVertical(forward: Boolean): ExitTransition =
        ExitTransition.None

    fun tabEnter(forward: Boolean): EnterTransition =
        EnterTransition.None

    fun tabExit(forward: Boolean): ExitTransition =
        ExitTransition.None

    fun previewEnter(): EnterTransition = EnterTransition.None

    fun previewExit(): ExitTransition = ExitTransition.None

    fun AnimatedContentTransitionScope<NavBackStackEntry>.isPeerSwitch(): Boolean =
        initialState.isTopLevel() && targetState.isTopLevel()

    fun AnimatedContentTransitionScope<NavBackStackEntry>.movesForward(): Boolean {
        val from = initialState.topLevelIndex() ?: return true
        val to = targetState.topLevelIndex() ?: return true
        return to > from
    }

    private fun NavBackStackEntry.topLevelIndex(): Int? = TopLevelDestination.entries
        .indexOfFirst { destination.hasRoute(it.route::class) }
        .takeIf { it >= 0 }

    private fun NavBackStackEntry.isTopLevel(): Boolean {
        val current = destination
        return when {
            current.hasRoute(Route.Home::class) ||
                    current.hasRoute(Route.Gallery::class) ||
                    current.hasRoute(Route.Settings::class) -> true

            current.hasRoute(Route.Files::class) -> toRoute<Route.Files>().folderId == null
            else -> false
        }
    }
}
