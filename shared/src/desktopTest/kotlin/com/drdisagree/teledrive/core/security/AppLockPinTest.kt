package com.drdisagree.teledrive.core.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockPinTest {

    @Test
    fun `correct pin verifies and wrong pin does not`() {
        val stored = AppLockPin.hash("2468")
        assertTrue(AppLockPin.verify("2468", stored))
        assertFalse(AppLockPin.verify("2469", stored))
        assertFalse(AppLockPin.verify("", stored))
    }

    @Test
    fun `hashes are salted and never contain the pin`() {
        val first = AppLockPin.hash("correct horse")
        val second = AppLockPin.hash("correct horse")
        assertNotEquals(first, second)
        assertFalse(first.contains("correct"))
    }

    @Test
    fun `malformed stored values never verify`() {
        assertFalse(AppLockPin.verify("2468", ""))
        assertFalse(AppLockPin.verify("2468", "2468"))
        assertFalse(AppLockPin.verify("2468", "v1:not-base64!:also-not!"))
    }

    @Test
    fun `minimum length is enforced by isAcceptable`() {
        assertFalse(AppLockPin.isAcceptable("123"))
        assertTrue(AppLockPin.isAcceptable("1234"))
    }
}
