package com.drdisagree.teledrive.desktop.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowsFolderDialogTest {

    @Test
    fun `S_OK and S_FALSE both balance with CoUninitialize`() {
        assertTrue(comMustUninitialize(0))
        assertTrue(comMustUninitialize(1))
        assertFalse(comMustUninitialize(-2147221008))
    }

    @Test
    fun `all display-name reads failing is unavailable not cancel`() {
        assertNull(comResultsOrUnavailable(3, emptyList()))
        assertEquals(emptyList<String>(), comResultsOrUnavailable(0, emptyList()))
        assertEquals(listOf("C:\\a"), comResultsOrUnavailable(2, listOf("C:\\a")))
    }
}
