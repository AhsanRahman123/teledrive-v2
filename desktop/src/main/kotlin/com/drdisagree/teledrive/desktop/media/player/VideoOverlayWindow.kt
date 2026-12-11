package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.awt.ComposePanel
import com.drdisagree.teledrive.core.common.SafeLog
import java.awt.Canvas
import java.awt.Color
import java.awt.Cursor
import java.awt.GraphicsDevice
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.HierarchyEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.geom.Area
import java.awt.image.BufferedImage
import javax.swing.JWindow
import javax.swing.SwingUtilities

/**
 * The control layer for the libmpv video surface.
 *
 * Why this exists: libmpv renders into a heavyweight AWT [Canvas]
 * through its `wid` option, painting natively into that window. Any
 * Compose content in the main window is underneath that native surface
 * — invisible, and pointer events over the video never reach it. That
 * is exactly how the 2.0 field test shipped a video with no controls.
 *
 * The fix is a separate heavyweight window: a transparent, non-focusable
 * [JWindow] owned by the main window, bounds-synced to the canvas,
 * holding a [ComposePanel] with the whole player face. The OS compositor
 * places it above the video surface, so the pills render over the video
 * and receive pointer input first. Fully transparent pixels are
 * click-through on Windows (layered-window alpha hit-testing), so a
 * click on the bare video still reaches the canvas listeners that
 * toggle the controls; where alpha hit-testing does not apply, the
 * face's own background handler takes the same click.
 *
 * Where per-pixel translucency is unavailable, the window is shaped to
 * the control zones instead (top pills, bottom pills, side buttons), so
 * the video is never covered by an opaque rectangle.
 *
 * Lifecycle mirrors the canvas: the overlay follows moves/resizes
 * (including fullscreen), hides when the canvas or its owner window is
 * hidden or minimised, and is disposed with the player. It never takes
 * keyboard focus, so the main window keeps the key map.
 */
internal class VideoOverlayWindow(private val canvas: Canvas) {

    private var window: JWindow? = null
    private var composePanel: ComposePanel? = null
    private var owner: Window? = null
    private var disposed = false
    private var cursorBlank = false

    /** True once the overlay window exists and is synced to the canvas. */
    val isAttached: Boolean get() = window != null

    private val syncListener = object : ComponentAdapter() {
        override fun componentMoved(event: ComponentEvent) = sync()
        override fun componentResized(event: ComponentEvent) = sync()
        override fun componentShown(event: ComponentEvent) = sync()
        override fun componentHidden(event: ComponentEvent) = sync()
    }

    private val ownerWindowListener = object : WindowAdapter() {
        override fun windowIconified(event: WindowEvent) = sync()
        override fun windowDeiconified(event: WindowEvent) = sync()
        override fun windowActivated(event: WindowEvent) = sync()
        override fun windowClosed(event: WindowEvent) = sync()
    }

    /**
     * Creates the overlay over [canvas] and sets its content. Returns
     * false when the canvas has no owner window yet (caller retries on
     * the next frame) or creation failed (caller falls back to inline
     * controls, which are buried but no worse than before).
     */
    fun attach(content: @Composable () -> Unit): Boolean {
        if (disposed) return false
        if (window != null) return true
        val ownerWindow = SwingUtilities.getWindowAncestor(canvas) ?: return false
        if (!canvas.isShowing) return false
        return runCatching {
            val panel = ComposePanel().apply {
                isOpaque = false
                background = TRANSPARENT
            }
            val overlay = JWindow(ownerWindow).apply {
                background = TRANSPARENT
                setFocusableWindowState(false)
                                add(panel)
            }
            panel.setContent(content)
            owner = ownerWindow
            composePanel = panel
            window = overlay
            canvas.addComponentListener(syncListener)
            ownerWindow.addComponentListener(syncListener)
            ownerWindow.addWindowListener(ownerWindowListener)
            canvas.addHierarchyListener { event ->
                if (event.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L ||
                    event.changeFlags and HierarchyEvent.PARENT_CHANGED.toLong() != 0L
                ) {
                    sync()
                }
            }
            applyCursor()
            sync()
            true
        }.getOrElse { error ->
            SafeLog.w(TAG, "Video overlay creation failed: ${error.message}")
            dispose()
            false
        }
    }

    /** Blank cursor while the controls are hidden (old app behaviour). */
    fun setCursorBlank(blank: Boolean) {
        if (cursorBlank == blank) return
        cursorBlank = blank
        applyCursor()
    }

    private fun applyCursor() {
        val cursor = if (cursorBlank) blankCursor else Cursor.getDefaultCursor()
        canvas.cursor = cursor
        window?.cursor = cursor
        composePanel?.cursor = cursor
    }

    private fun sync() {
        val overlay = window ?: return
        if (disposed) return
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater { sync() }
            return
        }
        val ownerWindow = owner
        val bounds = overlayBounds(
            canvasShowing = canvas.isShowing,
            canvasLocationOnScreen = runCatching { canvas.locationOnScreen }.getOrNull(),
            canvasWidth = canvas.width,
            canvasHeight = canvas.height,
            ownerVisible = ownerWindow?.isVisible == true,
            ownerIconified = (ownerWindow as? java.awt.Frame)?.let {
                it.extendedState and java.awt.Frame.ICONIFIED != 0
            } ?: false
        )
        if (bounds == null) {
            if (overlay.isVisible) overlay.isVisible = false
            return
        }
        if (overlay.bounds != bounds) {
            overlay.bounds = bounds
        }
        if (!perPixelTranslucencySupported) {
            overlay.shape = shapeFor(bounds.width, bounds.height)
        }
        if (!overlay.isVisible) {
            overlay.isVisible = true
        }
        // Stay directly above the owner (and therefore the video)
        // without claiming always-on-top over other applications.
        overlay.toFront()
    }

    private fun shapeFor(width: Int, height: Int): Area {
        val area = Area()
        overlayShapeZones(width, height).forEach { zone ->
            area.add(Area(zone))
        }
        return area
    }

    fun dispose() {
        if (disposed) return
        disposed = true
        canvas.removeComponentListener(syncListener)
        owner?.removeComponentListener(syncListener)
        owner?.removeWindowListener(ownerWindowListener)
        window?.let { overlay ->
            overlay.isVisible = false
            overlay.dispose()
        }
        window = null
        composePanel = null
        owner = null
        canvas.cursor = Cursor.getDefaultCursor()
    }

    private companion object {
        const val TAG = "VideoOverlay"
        val TRANSPARENT: Color = Color(0, 0, 0, 0)

        val blankCursor: Cursor by lazy {
            Toolkit.getDefaultToolkit().createCustomCursor(
                BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB),
                Point(0, 0),
                "blank"
            )
        }

        val perPixelTranslucencySupported: Boolean by lazy {
            runCatching {
                GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .defaultScreenDevice
                    .isWindowTranslucencySupported(
                        GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT
                    )
            }.getOrDefault(false)
        }
    }
}

/**
 * Where the overlay window belongs for the canvas's current state, or
 * null when it must be hidden (canvas not showing, owner hidden or
 * minimised, or a degenerate size). Pure, so the sync rules are pinned
 * by tests without a display.
 */
internal fun overlayBounds(
    canvasShowing: Boolean,
    canvasLocationOnScreen: Point?,
    canvasWidth: Int,
    canvasHeight: Int,
    ownerVisible: Boolean,
    ownerIconified: Boolean
): Rectangle? {
    if (!canvasShowing || !ownerVisible || ownerIconified) return null
    val location = canvasLocationOnScreen ?: return null
    if (canvasWidth <= 0 || canvasHeight <= 0) return null
    return Rectangle(location.x, location.y, canvasWidth, canvasHeight)
}

/**
 * The control zones used to shape the overlay window where per-pixel
 * translucency is unavailable: top pill row, bottom seek/transport
 * area, and the two side-corner buttons. Generous on purpose — a zone
 * that clips a pill is a broken control, a slightly larger zone only
 * covers a strip of video edge.
 */
internal fun overlayShapeZones(width: Int, height: Int): List<Rectangle> {
    if (width <= 0 || height <= 0) return emptyList()
    val topHeight = minOf(104, height)
    val bottomHeight = minOf(196, height)
    val sideWidth = minOf(76, width)
    val sideHeight = minOf(176, height)
    val sideY = ((height - sideHeight) / 2).coerceAtLeast(0)
    return listOf(
        Rectangle(0, 0, width, topHeight),
        Rectangle(0, (height - bottomHeight).coerceAtLeast(0), width, bottomHeight),
        Rectangle(0, sideY, sideWidth, sideHeight),
        Rectangle((width - sideWidth).coerceAtLeast(0), sideY, sideWidth, sideHeight)
    )
}
