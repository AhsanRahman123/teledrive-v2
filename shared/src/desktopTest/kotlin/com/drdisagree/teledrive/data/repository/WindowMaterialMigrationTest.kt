package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.domain.model.WindowMaterial
import com.drdisagree.teledrive.domain.model.migratedWindowMaterial
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Mica/Acrylic were removed in 2.1.5 (his Arke-fast-or-remove
 * rule). A saved material must land in the normal decorated
 * window on first launch, curing the persisted sizing bug.
 */
class WindowMaterialMigrationTest {

    @Test
    fun `saved mica and acrylic migrate to none`() {
        assertEquals(WindowMaterial.NONE, migratedWindowMaterial(WindowMaterial.MICA))
        assertEquals(WindowMaterial.NONE, migratedWindowMaterial(WindowMaterial.ACRYLIC))
        assertEquals(WindowMaterial.NONE, migratedWindowMaterial(WindowMaterial.NONE))
    }
}
