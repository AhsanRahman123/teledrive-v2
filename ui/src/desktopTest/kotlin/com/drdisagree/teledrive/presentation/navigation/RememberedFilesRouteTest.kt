package com.drdisagree.teledrive.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class RememberedFilesRouteTest {

    @Test
    fun `files returns to the folder it was left in`() {
        assertEquals(
            Route.Files("folder-1"),
            rememberedFilesRoute(Route.Trash, "folder-1", hasLast = true)
        )
        // Last place was the root: stay at the root.
        assertEquals(
            Route.Files(null),
            rememberedFilesRoute(Route.Home, null, hasLast = true)
        )
        // Never visited: root.
        assertEquals(
            Route.Files(null),
            rememberedFilesRoute(Route.Home, "folder-1", hasLast = false)
        )
        // Already in Files: tapping Files keeps the current folder.
        assertEquals(
            Route.Files("folder-2"),
            rememberedFilesRoute(Route.Files("folder-2"), "folder-1", hasLast = true)
        )
    }
}
