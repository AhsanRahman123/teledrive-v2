package com.drdisagree.teledrive.presentation.tabs

import com.drdisagree.teledrive.presentation.navigation.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellSessionCodecTest {

    @Test
    fun `route keys round trip for every tabbable route`() {
        val routes = listOf(
            Route.Home,
            Route.Files(),
            Route.Files("folder-9"),
            Route.Gallery,
            Route.Trash,
            Route.Channels,
            Route.Transfers,
            Route.Settings,
            Route.Collection("FAVORITES"),
            Route.Search(),
            Route.Search("folder-3")
        )
        for (route in routes) {
            val key = ShellRouteKeys.key(route)
            assertTrue("no key for $route", key != null)
            assertEquals(route, ShellRouteKeys.route(key!!))
        }
    }

    @Test
    fun `detail routes are not tabbable`() {
        assertNull(ShellRouteKeys.key(Route.Preview(fileId = "f1")))
        assertNull(ShellRouteKeys.key(Route.Onboarding))
        assertNull(ShellRouteKeys.key(Route.SettingsSection("BACKUP")))
    }

    @Test
    fun `session encode decode round trip`() {
        val session = ShellSession(
            tabs = listOf(Route.Home, Route.Files("a"), Route.Files()),
            activeKey = "files:a",
            closedKeys = listOf("trash"),
            splitOpen = true,
            paneKey = "files:"
        )
        assertEquals(session, ShellSessionCodec.decode(ShellSessionCodec.encode(session)))
    }

    @Test
    fun `blank and foreign text decode to a fresh shell`() {
        assertNull(ShellSessionCodec.decode(""))
        assertNull(ShellSessionCodec.decode("some other app's data"))
        assertNull(ShellSessionCodec.decode("v1\nactive=\nsplit=0\npane="))
    }

    @Test
    fun `unknown tab keys are skipped, known ones survive`() {
        // Includes a legacy colour-tag tab key from a pre-removal
        // session: it must be skipped, never crash the restore.
        val decoded = ShellSessionCodec.decode(
            "v1\nactive=files:x\nsplit=0\npane=\ntab=files:x\ntab=bogus:1\ntab=tagged:red\nclosed=trash"
        )
        assertEquals(listOf(Route.Files("x")), decoded?.tabs)
        assertEquals(listOf("trash"), decoded?.closedKeys)
    }
}
