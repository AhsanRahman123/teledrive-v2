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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import org.junit.Test

/**
 * Bisect for the delivered-build failure in which every top-level
 * destination renders blank in the desktop rail shell while the same
 * NavHost renders fine in the non-rail branch. Each test composes a
 * plain two-destination NavHost inside a different shell structure and
 * asserts the destination content is displayed, before and after a
 * navigation.
 */
@OptIn(ExperimentalTestApi::class)
class RailShellBisectTest {

    @Composable
    private fun PlainHost(
        controller: NavHostController,
        modifier: Modifier = Modifier,
        appTransitions: Boolean
    ) {
        if (appTransitions) {
            NavHost(
                navController = controller,
                startDestination = "home",
                modifier = modifier,
                enterTransition = {
                    if (isPeerSwitch()) NavigationTransitions.tabEnterVertical(movesForward())
                    else NavigationTransitions.sharedAxisEnter(forward = true)
                },
                exitTransition = {
                    if (isPeerSwitch()) NavigationTransitions.tabExitVertical(movesForward())
                    else NavigationTransitions.sharedAxisExit(forward = true)
                },
                popEnterTransition = {
                    if (isPeerSwitch()) NavigationTransitions.tabEnterVertical(movesForward())
                    else NavigationTransitions.sharedAxisEnter(forward = false)
                },
                popExitTransition = {
                    if (isPeerSwitch()) NavigationTransitions.tabExitVertical(movesForward())
                    else NavigationTransitions.sharedAxisExit(forward = false)
                }
            ) {
                composable("home") { Text("HOME CONTENT") }
                composable("files") { Text("FILES CONTENT") }
            }
        } else {
            NavHost(
                navController = controller,
                startDestination = "home",
                modifier = modifier
            ) {
                composable("home") { Text("HOME CONTENT") }
                composable("files") { Text("FILES CONTENT") }
            }
        }
    }

    @Composable
    private fun Rail() {
        NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                repeat(3) {
                    NavigationRailItem(
                        selected = it == 0,
                        onClick = {},
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text("Item $it") }
                    )
                }
            }
        }
    }

    /** A: the exact Phase 3 rail-branch structure, with the app's transitions. */
    @Test
    fun replicaStructureWithAppTransitions() = runDesktopComposeUiTest(width = 1280, height = 800) {
        lateinit var controller: NavHostController
        setContent {
            MaterialTheme {
                controller = rememberNavController()
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Rail()
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            PlainHost(
                                controller = controller,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .consumeWindowInsets(
                                        WindowInsets.systemBars.only(WindowInsetsSides.Start)
                                    ),
                                appTransitions = true
                            )
                        }
                    }
                }
            }
        }
        onNodeWithText("HOME CONTENT").assertIsDisplayed()
        runOnIdle { controller.navigate("files") }
        mainClock.advanceBy(1000)
        waitForIdle()
        onNodeWithText("FILES CONTENT").assertIsDisplayed()
    }

    /** B: the exact Phase 3 rail-branch structure, default transitions. */
    @Test
    fun replicaStructureDefaultTransitions() = runDesktopComposeUiTest(width = 1280, height = 800) {
        lateinit var controller: NavHostController
        setContent {
            MaterialTheme {
                controller = rememberNavController()
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Rail()
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            PlainHost(
                                controller = controller,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .consumeWindowInsets(
                                        WindowInsets.systemBars.only(WindowInsetsSides.Start)
                                    ),
                                appTransitions = false
                            )
                        }
                    }
                }
            }
        }
        onNodeWithText("HOME CONTENT").assertIsDisplayed()
        runOnIdle { controller.navigate("files") }
        mainClock.advanceBy(1000)
        waitForIdle()
        onNodeWithText("FILES CONTENT").assertIsDisplayed()
    }

    /** C: the upstream structure — NavHost as a direct Row child with fillMaxSize. */
    @Test
    fun upstreamStructureWithAppTransitions() = runDesktopComposeUiTest(width = 1280, height = 800) {
        lateinit var controller: NavHostController
        setContent {
            MaterialTheme {
                controller = rememberNavController()
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Rail()
                    PlainHost(
                        controller = controller,
                        modifier = Modifier
                            .fillMaxSize()
                            .consumeWindowInsets(
                                WindowInsets.systemBars.only(WindowInsetsSides.Start)
                            ),
                        appTransitions = true
                    )
                }
            }
        }
        onNodeWithText("HOME CONTENT").assertIsDisplayed()
        runOnIdle { controller.navigate("files") }
        mainClock.advanceBy(1000)
        waitForIdle()
        onNodeWithText("FILES CONTENT").assertIsDisplayed()
    }
}
