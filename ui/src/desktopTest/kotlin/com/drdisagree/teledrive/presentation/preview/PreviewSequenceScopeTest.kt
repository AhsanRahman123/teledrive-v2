package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.domain.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Field test 2.1.1 problem 6: opening a picture from a subtype section
 * (GIF / WebP inside Pictures) paged into unrelated pictures because the
 * preview sequence dropped the subtype filter. The sequence must carry
 * the section's extensions all the way into the route.
 */
class PreviewSequenceScopeTest {

    @Test
    fun subtypeExtensionsSurviveIntoTheRoute() {
        val route = PreviewSequence(
            categories = listOf(FileCategory.IMAGE),
            extensions = listOf("gif", "webp")
        ).routeFor("file-1")
        assertEquals("gif,webp", route.extensions)
    }

    @Test
    fun noSubtypeMeansNoExtensionFilter() {
        val route = PreviewSequence(
            categories = listOf(FileCategory.IMAGE)
        ).routeFor("file-1")
        assertEquals(null, route.extensions)
    }
}
