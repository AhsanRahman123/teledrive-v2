package com.drdisagree.teledrive.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavouritePresentationTest {

    private fun folder(id: String, name: String = id) = DriveFolder(
        id = id,
        parentId = null,
        name = name,
        isHidden = false,
        isArchived = false,
        isFavorite = true,
        trashedAt = null,
        createdAt = 0,
        modifiedAt = 0
    )

    @Test
    fun `folders keep their incoming order until the user orders them`() {
        val folders = listOf(folder("a"), folder("b"), folder("c"))
        assertEquals(folders, FavouritePresentation.ordered("", folders))
    }

    @Test
    fun `ordered folders come first, the rest keep their order`() {
        val encoded = FavouritePresentation.withOrder("", listOf("c", "a"))
        val folders = listOf(folder("a"), folder("b"), folder("c"))
        assertEquals(
            listOf("c", "a", "b"),
            FavouritePresentation.ordered(encoded, folders).map { it.id }
        )
    }

    @Test
    fun `order entries for folders that are gone are ignored`() {
        val encoded = FavouritePresentation.withOrder("", listOf("gone", "b"))
        val folders = listOf(folder("a"), folder("b"))
        assertEquals(
            listOf("b", "a"),
            FavouritePresentation.ordered(encoded, folders).map { it.id }
        )
    }

    @Test
    fun `an alias renames the favourite without renaming the folder`() {
        val encoded = FavouritePresentation.withAlias("", "a", "Tax papers")
        val folder = folder("a", name = "2024")
        assertEquals("Tax papers", FavouritePresentation.displayName(encoded, folder))
        assertEquals("2024", folder.name)
        assertEquals("Tax papers", FavouritePresentation.aliasFor(encoded, "a"))
    }

    @Test
    fun `a blank alias clears it and the real name shows again`() {
        var encoded = FavouritePresentation.withAlias("", "a", "Papers")
        encoded = FavouritePresentation.withAlias(encoded, "a", "  ")
        assertNull(FavouritePresentation.aliasFor(encoded, "a"))
        assertEquals("2024", FavouritePresentation.displayName(encoded, folder("a", "2024")))
    }

    @Test
    fun `aliases survive an order change and round trip through the encoding`() {
        var encoded = FavouritePresentation.withAlias("", "a", "Trips \\ 2026\nGoa")
        encoded = FavouritePresentation.withOrder(encoded, listOf("b", "a"))
        val decoded = FavouritePresentation.decode(encoded)
        assertEquals(listOf("b", "a"), decoded.order)
        assertEquals("Trips \\ 2026\nGoa", decoded.aliases["a"])
        assertEquals(encoded, FavouritePresentation.encode(decoded))
    }

    @Test
    fun `malformed lines are ignored, never fatal`() {
        val state = FavouritePresentation.decode("junk\no:\na:noequals\no:ok\na:ok=Named")
        assertEquals(listOf("ok"), state.order)
        assertEquals(mapOf("ok" to "Named"), state.aliases)
    }
}
