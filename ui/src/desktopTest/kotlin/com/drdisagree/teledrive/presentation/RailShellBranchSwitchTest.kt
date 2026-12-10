package com.drdisagree.teledrive.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Text

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Test

/**
 * Second bisect for the blank-destination failure: in the real app the
 * SAME NavController is hosted by two different NavHost instances over
 * time — at startup the current entry is null, so the non-rail branch
 * (a plain Box + NavHost) composes first; once the entry resolves to a
 * top-level destination the shell switches to the rail branch, which
 * composes a second NavHost around the same controller, disposing the
 * first. This test reproduces that hand-off and asserts the content
 * survives it, and a navigation after it.
 */
@OptIn(ExperimentalTestApi::class)
class RailShellBranchSwitchTest {

    @Test
    fun contentSurvivesBranchSwitch() = runDesktopComposeUiTest(width = 1280, height = 800) {
        lateinit var controller: NavHostController
        setContent {
            MaterialTheme {
                controller = rememberNavController()
                var railState by remember { mutableStateOf(false) }
                if (railState) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        NavigationRail {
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
                                    startDestination = "home",
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                ) {
                                    composable("home") { Text("HOME CONTENT") }
                                    composable("files") { Text("FILES CONTENT") }
                                }
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = controller,
                            startDestination = "home",
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable("home") { Text("HOME CONTENT") }
                            composable("files") { Text("FILES CONTENT") }
                        }
                    }
                }
                // Flip to the rail branch after the first composition,
                // the way the real shell does when the entry resolves.
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    railState = true
                }
            }
        }
        waitForIdle()
        onNodeWithText("HOME CONTENT").assertIsDisplayed()
        runOnIdle { controller.navigate("files") }
        waitForIdle()
        onNodeWithText("FILES CONTENT").assertIsDisplayed()
    }
}
