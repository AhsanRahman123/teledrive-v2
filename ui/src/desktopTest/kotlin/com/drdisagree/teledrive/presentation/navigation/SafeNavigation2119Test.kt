package com.drdisagree.teledrive.presentation.navigation

import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sidebar navigation after a drive switch (2.1.19): a
 * deliberate destination click is never dropped because
 * the current entry is not RESUMED; only the exact
 * double-tap on the destination already on top is.
 */
class SafeNavigation2119Test {

    @Test
    fun everySidebarDestinationAllowedFromEveryDriveState() {
        for (state in listOf(
            Lifecycle.State.CREATED,
            Lifecycle.State.STARTED,
            Lifecycle.State.RESUMED
        )) {
            assertTrue(
                "Gallery from Files in $state",
                navigationAllowed(state, sameDestinationOnTop = false)
            )
        }
        assertFalse(
            navigationAllowed(null, sameDestinationOnTop = false)
        )
        assertFalse(
            navigationAllowed(
                Lifecycle.State.DESTROYED,
                sameDestinationOnTop = false
            )
        )
        assertFalse(
            "double-tap same destination",
            navigationAllowed(
                Lifecycle.State.RESUMED,
                sameDestinationOnTop = true
            )
        )
    }
}
