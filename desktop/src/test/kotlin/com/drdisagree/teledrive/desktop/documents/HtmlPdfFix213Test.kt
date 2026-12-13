package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfAnnotationRecord
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfChar
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfTextPage
import com.drdisagree.teledrive.desktop.ui.TextInputFocusGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.3 HTML+PDF slice: the pure decisions behind the field-test fixes. */
class HtmlPdfFix213Test {

    @Test
    fun textInputGuardBlocksSwitchKeysOnlyWhileTyping() {
        val guard = TextInputFocusGuard()
        assertFalse(guard.isTextInputFocused)
        guard.acquire()
        guard.acquire()
        assertTrue(guard.isTextInputFocused)
        guard.release()
        assertTrue(guard.isTextInputFocused)
        guard.release()
        assertFalse(guard.isTextInputFocused)
        // A stray extra release never drives the count negative and
        // wedges the guard shut for the next field.
        guard.release()
        guard.acquire()
        assertTrue(guard.isTextInputFocused)
    }

    @Test
    fun htmlSwitchKeysNeverFireWhileTypingInPage() {
        assertEquals(-1, htmlSwitchDirection("W", ctrl = false, alt = false, editable = false))
        assertEquals(1, htmlSwitchDirection("E", ctrl = false, alt = false, editable = false))
        assertNull(htmlSwitchDirection("W", ctrl = false, alt = false, editable = true))
        assertNull(htmlSwitchDirection("E", ctrl = true, alt = false, editable = false))
        assertNull(htmlSwitchDirection("E", ctrl = false, alt = true, editable = false))
        assertNull(htmlSwitchDirection("Q", ctrl = false, alt = false, editable = false))
    }

    @Test
    fun htmlFullscreenKeyNeverFiresWhileTypingInPage() {
        org.junit.Assert.assertTrue(
            htmlFullscreenKey("F", ctrl = false, alt = false, editable = false)
        )
        org.junit.Assert.assertFalse(
            htmlFullscreenKey("F", ctrl = false, alt = false, editable = true)
        )
        org.junit.Assert.assertFalse(
            htmlFullscreenKey("F", ctrl = true, alt = false, editable = false)
        )
        org.junit.Assert.assertFalse(
            htmlFullscreenKey("Q", ctrl = false, alt = false, editable = false)
        )
    }

    @Test
    fun htmlZoomReflowsWithCssZoomNotViewTransform() {
        val script = htmlZoomScript(1.21f)
        // CSS zoom reflows layout (gaps scale, sticky headers stay
        // glued); the old WebView.zoom transform cramped links and
        // left the damage behind after zooming back.
        assertTrue(script.contains("documentElement.style.zoom"))
        assertTrue(script.contains("1.21"))
        // Scroll position is kept proportionally, browser-style.
        assertTrue(script.contains("scrollTo"))
    }

    @Test
    fun htmlSelectionGuardSuppressesCardClickAfterDragOrRightClick() {
        val script = htmlSelectionGuardScript()
        assertTrue(script.contains("mousedown"))
        assertTrue(script.contains("contextmenu"))
        assertTrue(script.contains("getSelection"))
        assertTrue(script.contains("stopPropagation"))
        // The native context menu (Copy) must still appear.
        assertFalse(script.contains("contextmenu',function(e){e.preventDefault"))
    }

    @Test
    fun zoomCoalescerAppliesOnlyLatestStep() {
        val coalescer = ZoomCoalescer()
        assertTrue(coalescer.offer(1.1f))
        // Rapid clicks while one apply is pending: no new runnable is
        // queued, the pending one picks up the latest value — steps
        // are never dropped and never replayed stale.
        assertFalse(coalescer.offer(1.21f))
        assertFalse(coalescer.offer(1.33f))
        assertEquals(1.33f, coalescer.drain())
        assertNull(coalescer.drain())
        assertTrue(coalescer.offer(1f))
        assertEquals(1f, coalescer.drain())
    }

    @Test
    fun pdfDefaultFitIsActualSize() {
        assertEquals(PdfFitMode.ACTUAL.name, DocumentViewState().fitMode)
    }

    private fun record(underline: Boolean, left: Float = 10f) = PdfAnnotationRecord(
        pageIndex = 0,
        rects = listOf(PdfRectF(left, 20f, left + 50f, 32f)),
        underline = underline,
        colorArgb = 0
    )

    @Test
    fun annotationToggleFindsSameHighlightForReclickCancel() {
        val existing = listOf(record(underline = false), record(underline = true, left = 200f))
        // Same page, same kind, same rects (within a point): re-click cancels.
        assertEquals(0, PdfAnnotationToggle.matchIndex(existing, record(underline = false, left = 10.4f)))
        // Underline over a highlight is a different change, not a cancel.
        assertEquals(-1, PdfAnnotationToggle.matchIndex(existing, record(underline = true)))
        assertEquals(1, PdfAnnotationToggle.matchIndex(existing, record(underline = true, left = 200f)))
        assertEquals(-1, PdfAnnotationToggle.matchIndex(emptyList(), record(underline = false)))
    }

    @Test
    fun pdfUndoStackIsBoundedAndLifo() {
        val stack = PdfUndoStack<String>(cap = 3)
        assertFalse(stack.canUndo)
        stack.push("a"); stack.push("b"); stack.push("c"); stack.push("d")
        assertTrue(stack.canUndo)
        assertEquals("d", stack.pop())
        assertEquals("c", stack.pop())
        assertEquals("b", stack.pop())
        assertNull(stack.pop())
        assertFalse(stack.canUndo)
    }

    @Test
    fun selectionRectsStayGluedPerLine() {
        val chars = (0 until 6).map { i ->
            PdfChar(
                index = i,
                ch = 'a' + i,
                bounds = PdfRectF(i * 10f, if (i < 3) 0f else 20f, i * 10f + 8f, if (i < 3) 12f else 32f),
                line = if (i < 3) 0 else 1
            )
        }
        val page = PdfTextPage(pageIndex = 0, text = "abcdef", chars = chars)
        val rects = page.rectsFor(1..4)
        assertEquals(2, rects.size)
        assertEquals(PdfRectF(10f, 0f, 28f, 12f), rects[0])
        assertEquals(PdfRectF(30f, 20f, 48f, 32f), rects[1])
        assertEquals(2, page.charIndexAt(24f, 6f))
        assertEquals(4, page.charIndexAt(44f, 26f))
    }
}
