package com.drdisagree.teledrive.core.files

import org.junit.Assert.assertEquals
import org.junit.Test

/** Live F11: %24 folder names display decoded. */
class DecodePercentEncodedNameTest {

    @Test
    fun doubleAndSingleEncodedDecode() {
        assertEquals("$24bijoy", decodePercentEncodedName("%%24bijoy"))
        assertEquals("$24bijoy", decodePercentEncodedName("%24bijoy"))
        assertEquals("$24Bijoy$", decodePercentEncodedName("%%24Bijoy%%24"))
        assertEquals("a b", decodePercentEncodedName("a%20b"))
    }

    @Test
    fun literalPercentStays() {
        assertEquals("100% done", decodePercentEncodedName("100% done"))
        assertEquals("50%off", decodePercentEncodedName("50%off"))
        assertEquals("plain", decodePercentEncodedName("plain"))
    }
}
