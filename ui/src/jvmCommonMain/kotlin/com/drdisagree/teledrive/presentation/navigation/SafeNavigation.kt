package com.drdisagree.teledrive.presentation.navigation

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder

/**
 * Compose keeps delivering taps during exit transitions, so a
 * double tap would stack the destination twice. The old gate
 * dropped every navigation while the current entry was not
 * RESUMED — after a drive switch that state could stick, and
 * deliberate sidebar clicks (Gallery) silently did nothing,
 * repeatedly, with Files staying on show (2.1.19 must-fix).
 *
 * Now: navigation is allowed whenever a current entry exists
 * at CREATED or above, except re-navigating to the exact
 * destination already on top (the double-tap case). A
 * deliberate click is never silently dropped.
 */
internal fun navigationAllowed(
    currentState: Lifecycle.State?,
    sameDestinationOnTop: Boolean
): Boolean =
    currentState != null &&
        currentState.isAtLeast(Lifecycle.State.CREATED) &&
        !sameDestinationOnTop

private fun NavHostController.readyFor(route: Route): Boolean {
    val entry = currentBackStackEntry ?: return false
    val sameOnTop = runCatching {
        entry.destination.route == route::class.qualifiedName ||
            entry.destination.hasRoute(route::class)
    }.getOrDefault(false) && route !is Route.Files &&
        route !is Route.Collection && route !is Route.Search &&
        route !is Route.Preview && route !is Route.GalleryAlbum &&
        route !is Route.GalleryAudioFolder
    return navigationAllowed(
        entry.lifecycle.currentState, sameOnTop
    )
}

fun NavHostController.navigateOnce(route: Route) {
    if (readyFor(route)) navigate(route)
}

fun NavHostController.navigateOnce(
    route: Route,
    builder: NavOptionsBuilder.() -> Unit
) {
    if (readyFor(route)) navigate(route, builder)
}

fun NavHostController.popBackStackOnce() {
    val entry = currentBackStackEntry ?: return
    if (entry.lifecycle.currentState
            .isAtLeast(Lifecycle.State.CREATED)
    ) {
        popBackStack()
    }
}
