package com.drdisagree.teledrive.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.presentation.navigation.TopLevelDestination
import com.drdisagree.teledrive.presentation.platform.ClaimViewerOpen
import com.drdisagree.teledrive.presentation.platform.ViewerOpenState
import com.drdisagree.teledrive.presentation.transfers.transferWidgetVisible
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guardian HOLD fixes 2026-12-24 (PC): the DirectLook overlay
 * (Space preview / back-to-video expand) claims the viewer-open
 * signal for its composed span so widgets never show inside it,
 * and keep-alive section restore never resurrects a different
 * collection over the one tapped.
 */
@OptIn(ExperimentalTestApi::class)
class GuardianHold20261224Test {

    private fun widgetsVisible(state: ViewerOpenState): Boolean =
        transferWidgetVisible(
            Route.Files(), enabled = true,
            miniPlayerActive = false, fullscreen = false,
            preferencesLoaded = true,
            viewerOpen = state.open
        )

    @Test
    fun `directlook claim hides widgets while composed, returns on close`() {
        val state = ViewerOpenState()
        var directLookOpen by mutableStateOf(false)
        runDesktopComposeUiTest(width = 400, height = 300) {
            setContent {
                // The exact seam DirectLookHost composes while its
                // request is open (loading scrim included), reading
                // Main's hoisted instance the widget gate reads.
                if (directLookOpen) ClaimViewerOpen(state)
            }
            runOnIdle {
                assertFalse(state.open)
                assertTrue(widgetsVisible(state))
            }
            directLookOpen = true
            runOnIdle {
                assertTrue("claim must raise viewer-open", state.open)
                assertFalse(
                    "widgets must never show inside DirectLook",
                    widgetsVisible(state)
                )
            }
            directLookOpen = false
            runOnIdle {
                assertFalse(state.open)
                assertTrue(
                    "widgets return when DirectLook closes",
                    widgetsVisible(state)
                )
            }
        }
    }

    @Test
    fun `nested viewer claims count, inner close keeps gate shut`() {
        // DirectLook over a Preview (or the reverse): closing one
        // must not reopen the gate while the other is on screen.
        val state = ViewerOpenState()
        var outer by mutableStateOf(true)
        var inner by mutableStateOf(true)
        runDesktopComposeUiTest(width = 400, height = 300) {
            setContent {
                if (outer) ClaimViewerOpen(state)
                if (inner) ClaimViewerOpen(state)
            }
            runOnIdle { assertTrue(state.open) }
            inner = false
            runOnIdle {
                assertTrue("outer viewer still open", state.open)
                assertFalse(widgetsVisible(state))
            }
            outer = false
            runOnIdle {
                assertFalse(state.open)
                assertTrue(widgetsVisible(state))
            }
        }
    }

    @Test
    fun `collection sections never restore, other sections keep alive`() {
        // Favourites/Offline/Archived/Hidden share one
        // Route.Collection destination: restoring could
        // resurrect whichever collection was saved last over
        // the one just tapped (Android slice F guard, mirrored).
        val collections = listOf(
            TopLevelDestination.FAVORITES,
            TopLevelDestination.OFFLINE,
            TopLevelDestination.ARCHIVED,
            TopLevelDestination.HIDDEN
        )
        for (destination in collections) {
            assertTrue(destination.route is Route.Collection)
            assertFalse(
                "$destination must stay fresh, never restore",
                topLevelRestoreState(destination.route)
            )
        }
        for (destination in TopLevelDestination.entries) {
            if (destination in collections) continue
            assertTrue(
                "$destination keeps its keep-alive restore",
                topLevelRestoreState(destination.route)
            )
        }
        // The sidebar passes the resolved target route, which
        // for Files is the remembered folder route.
        assertTrue(topLevelRestoreState(Route.Files("folder-1")))
        assertFalse(topLevelRestoreState(Route.Collection("FAVORITES")))
        assertFalse(
            topLevelRestoreState(Route.Collection("AVAILABLE_OFFLINE"))
        )
    }
}
