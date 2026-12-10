package com.drdisagree.teledrive.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.drdisagree.teledrive.presentation.navigation.NavigationTransitions
import com.drdisagree.teledrive.presentation.navigation.NavigationTransitions.isPeerSwitch
import com.drdisagree.teledrive.presentation.navigation.NavigationTransitions.movesForward
import com.drdisagree.teledrive.presentation.navigation.Route
import org.junit.Test

/**
 * Third bisect for the blank-destination failure: the real typed routes
 * and the real transition selection from AppNavHost — including the
 * vertical tab motion used for peer switches (Home -> Files), which the
 * string-route replica never exercised because isPeerSwitch() only
 * recognises the typed routes.
 */
@OptIn(ExperimentalTestApi::class)
class RailShellTypedRoutesTest {

    @Test
    fun typedRoutesWithVerticalTabMotion() = runDesktopComposeUiTest(width = 1280, height = 800) {
        lateinit var controller: NavHostController
        setContent {
            MaterialTheme {
                controller = rememberNavController()
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        NavigationRailItem(
                            selected = true,
                            onClick = {},
                            icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                            label = { Text("Home") }
                        )
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            NavHost(
                                navController = controller,
                                startDestination = Route.Home,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .consumeWindowInsets(
                                        WindowInsets.systemBars.only(WindowInsetsSides.Start)
                                    ),
                                enterTransition = {
                                    if (isPeerSwitch()) {
                                        NavigationTransitions.tabEnterVertical(movesForward())
                                    } else {
                                        NavigationTransitions.sharedAxisEnter(forward = true)
                                    }
                                },
                                exitTransition = {
                                    if (isPeerSwitch()) {
                                        NavigationTransitions.tabExitVertical(movesForward())
                                    } else {
                                        NavigationTransitions.sharedAxisExit(forward = true)
                                    }
                                },
                                popEnterTransition = {
                                    if (isPeerSwitch()) {
                                        NavigationTransitions.tabEnterVertical(movesForward())
                                    } else {
                                        NavigationTransitions.sharedAxisEnter(forward = false)
                                    }
                                },
                                popExitTransition = {
                                    if (isPeerSwitch()) {
                                        NavigationTransitions.tabExitVertical(movesForward())
                                    } else {
                                        NavigationTransitions.sharedAxisExit(forward = false)
                                    }
                                }
                            ) {
                                composable<Route.Home> { Text("HOME CONTENT") }
                                composable<Route.Files> { Text("FILES CONTENT") }
                                composable<Route.Collection> { Text("COLLECTION CONTENT") }
                                composable<Route.Settings> { Text("SETTINGS CONTENT") }
                            }
                        }
                    }
                }
            }
        }
        onNodeWithText("HOME CONTENT").assertIsDisplayed()
        runOnIdle { controller.navigate(Route.Files()) }
        waitForIdle()
        onNodeWithText("FILES CONTENT").assertIsDisplayed()
        runOnIdle { controller.navigate(Route.Collection("FAVORITES")) }
        waitForIdle()
        onNodeWithText("COLLECTION CONTENT").assertIsDisplayed()
        runOnIdle { controller.navigate(Route.Settings) }
        waitForIdle()
        onNodeWithText("SETTINGS CONTENT").assertIsDisplayed()
    }
}
