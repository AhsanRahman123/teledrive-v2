package com.drdisagree.teledrive.core.transfer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.6 slice 3: a large single-file upload starts sending at
 * once instead of pinning on "Preparing · 0 B" while the whole
 * file is hashed first (679 MB verdict).
 */
class Slice3UploadHashTest {

    @Test
    fun `large non-split upload does not hash up front`() {
        val mb679 = 679L * 1024 * 1024
        assertFalse(
            TransferExecutor.shouldHashUpFront(mb679, splitsIntoParts = false)
        )
        assertFalse(
            TransferExecutor.shouldHashUpFront(
                3L * 1024 * 1024 * 1024, splitsIntoParts = false
            )
        )
    }

    @Test
    fun `small non-split upload still hashes up front`() {
        assertTrue(
            TransferExecutor.shouldHashUpFront(
                10L * 1024 * 1024, splitsIntoParts = false
            )
        )
    }

    @Test
    fun `split upload hashes while sealing, never up front`() {
        assertFalse(
            TransferExecutor.shouldHashUpFront(
                10L * 1024 * 1024, splitsIntoParts = true
            )
        )
    }
}
