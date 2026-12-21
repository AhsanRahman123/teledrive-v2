package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.9 HTML round (crashes C2/C3 + error-on-open): the
 * watchdog probes before it fails, a rendered page never
 * errors, bridge re-injection restores W/E, the engine cache
 * is hard-capped, and quiescing components park in a bounded
 * graveyard instead of being freed under native callbacks.
 */
class HtmlGate219Test {

    private val uri = "file:///C:/docs/a%20b.html"

    @Test
    fun `probe accepts a rendered page at the expected address`() {
        assertEquals(
            HtmlProbeOutcome.PAINTED,
            htmlProbeOutcome("complete|file:///C:/docs/a b.html", uri)
        )
        assertEquals(
            HtmlProbeOutcome.PAINTED,
            htmlProbeOutcome("interactive|$uri", uri)
        )
    }

    @Test
    fun `probe rejects blank loading and wrong address`() {
        assertEquals(
            HtmlProbeOutcome.NOT_PAINTED,
            htmlProbeOutcome("complete|about:blank", uri)
        )
        assertEquals(
            HtmlProbeOutcome.NOT_PAINTED,
            htmlProbeOutcome("loading|$uri", uri)
        )
        assertEquals(
            HtmlProbeOutcome.NOT_PAINTED,
            htmlProbeOutcome("complete|file:///C:/docs/other.html", uri)
        )
    }

    @Test
    fun `probe with no usable answer is unknown`() {
        assertEquals(HtmlProbeOutcome.UNKNOWN, htmlProbeOutcome(null, uri))
        assertEquals(HtmlProbeOutcome.UNKNOWN, htmlProbeOutcome("", uri))
        assertEquals(
            HtmlProbeOutcome.UNKNOWN,
            htmlProbeOutcome("garbage", uri)
        )
    }

    @Test
    fun `watchdog never acts detached disposed or stale`() {
        for (probe in HtmlProbeOutcome.entries) {
            assertEquals(
                HtmlWatchdogDecision.NO_OP,
                htmlWatchdogDecision(
                    isAttached = false, disposed = false,
                    generationCurrent = true, probe = probe,
                    retriesUsed = 0, extensionsUsed = 0
                )
            )
            assertEquals(
                HtmlWatchdogDecision.NO_OP,
                htmlWatchdogDecision(
                    isAttached = true, disposed = true,
                    generationCurrent = true, probe = probe,
                    retriesUsed = 0, extensionsUsed = 0
                )
            )
            assertEquals(
                HtmlWatchdogDecision.NO_OP,
                htmlWatchdogDecision(
                    isAttached = true, disposed = false,
                    generationCurrent = false, probe = probe,
                    retriesUsed = 0, extensionsUsed = 0
                )
            )
        }
    }

    @Test
    fun `rendered page is accepted even after the retry`() {
        assertEquals(
            HtmlWatchdogDecision.ACCEPT_PAINTED,
            htmlWatchdogDecision(
                isAttached = true, disposed = false,
                generationCurrent = true,
                probe = HtmlProbeOutcome.PAINTED,
                retriesUsed = 1, extensionsUsed = 2
            )
        )
    }

    @Test
    fun `blank page retries twice then fails, unknown extends bounded`() {
        assertEquals(
            HtmlWatchdogDecision.RETRY_NAVIGATION,
            htmlWatchdogDecision(
                true, false, true, HtmlProbeOutcome.NOT_PAINTED, 0, 0
            )
        )
        assertEquals(
            HtmlWatchdogDecision.RETRY_NAVIGATION,
            htmlWatchdogDecision(
                true, false, true, HtmlProbeOutcome.NOT_PAINTED, 1, 0
            )
        )
        assertEquals(
            HtmlWatchdogDecision.FAIL,
            htmlWatchdogDecision(
                true, false, true, HtmlProbeOutcome.NOT_PAINTED, 2, 0
            )
        )
        assertEquals(
            HtmlWatchdogDecision.EXTEND,
            htmlWatchdogDecision(
                true, false, true, HtmlProbeOutcome.UNKNOWN, 1, 0
            )
        )
        assertEquals(
            HtmlWatchdogDecision.FAIL,
            htmlWatchdogDecision(
                true, false, true, HtmlProbeOutcome.UNKNOWN, 2, 4
            )
        )
    }

    @Test
    fun `bridge re-injects only for a rendered key-dead page`() {
        assertTrue(
            htmlShouldReinjectBridge(HtmlProbeOutcome.PAINTED, false)
        )
        assertFalse(
            htmlShouldReinjectBridge(HtmlProbeOutcome.PAINTED, true)
        )
        assertFalse(
            htmlShouldReinjectBridge(HtmlProbeOutcome.NOT_PAINTED, false)
        )
    }

    @Test
    fun `cache hard cap reuses detached or goes transient`() {
        assertEquals(
            HtmlCacheAcquire.HIT,
            htmlCacheAcquireDecision(true, 4, 4, hasDetached = false)
        )
        assertEquals(
            HtmlCacheAcquire.CREATE_CACHED,
            htmlCacheAcquireDecision(false, 3, 4, hasDetached = false)
        )
        assertEquals(
            HtmlCacheAcquire.REUSE_DETACHED,
            htmlCacheAcquireDecision(false, 4, 4, hasDetached = true)
        )
        assertEquals(
            HtmlCacheAcquire.CREATE_TRANSIENT,
            htmlCacheAcquireDecision(false, 4, 4, hasDetached = false)
        )
    }

    @Test
    fun `graveyard is bounded and evicts longest parked`() {
        val graveyard = HtmlGraveyard<String>(capacity = 2)
        assertNull(graveyard.park("a"))
        assertNull(graveyard.park("b"))
        assertEquals("a", graveyard.park("c"))
        assertEquals(2, graveyard.size())
        assertTrue(graveyard.remove("b"))
        assertFalse(graveyard.remove("b"))
        assertEquals(1, graveyard.size())
    }
}
