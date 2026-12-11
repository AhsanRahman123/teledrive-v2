package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.awt.RenderSettings
import com.drdisagree.teledrive.core.common.SafeLog
import java.awt.Canvas
import java.awt.Color
import java.awt.Cursor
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
import javax.swing.JComponent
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
 * and receive pointer input first.
 *
 * Transparency needs three mechanisms, because the first alone proved
 * not to composite on Windows (CI 2026-12-11: the video centre sampled
 * black through the overlay):
 * 1. The panel renders offscreen into Swing graphics
 *    ([RenderSettings.SwingGraphics]), so Compose alpha is blended by
 *    Swing/AWT into the translucent window. The default direct Skia
 *    surface is opaque (DXGI alpha ignored) no matter what background
 *    the window or panel declares.
 * 2. The window is ALWAYS shaped to the control zones
 *    ([overlayShapeZones]): the bare-video centre is not part of the
 *    window at all, so it cannot be covered even if alpha compositing
 *    fails entirely on some driver/DWM combination, and clicks, moves
 *    and wheel over the centre reach the canvas listeners directly.
 *    Zones expand ([setExpandedZones]) only while a card or centre
 *    message is actually showing.
 * 3. Window, root pane, content pane and panel are all non-opaque
 *    with a fully transparent background, so no Swing layer paints an
 *    opaque rectangle under the face.
 *
 * Lifecycle mirrors the canvas: the overlay follows moves/resizes
 * (including fullscreen), hides when the canvas or its owner window is
 * hidden or minimised, and is disposed with the player. It never takes
 * keyboard focus, so the main window keeps the key map.
 */
internal class VideoOverlayWindow(
    private val canvas: Canvas,
    density: Float = 1f
) {

    private var window: JWindow? = null
    private var composePanel: ComposePanel? = null
    private var owner: Window? = null
    private var disposed = false
    private var cursorBlank = false

    /** Face density (dp per AWT px), so shape zones track the pills. */
    private var densityScale: Float = density.coerceIn(0.5f, 3f)

    /** Card column / centre zones included while they are showing. */
    private var expandedCards = false
    private var expandedCentre = false

    /** Last shape applied, so sync does not re-shape on every move. */
    private var appliedShapeKey: String? = null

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
    @OptIn(ExperimentalComposeUiApi::class)
    fun attach(content: @Composable () -> Unit): Boolean {
        if (disposed) return false
        if (window != null) return true
        val ownerWindow = SwingUtilities.getWindowAncestor(canvas) ?: return false
        if (!canvas.isShowing) return false
        return runCatching {
            // Belt to the per-panel setting below: if Compose has not
            // read its flags yet in this process, this turns offscreen
            // rendering on for panels created from here.
            System.setProperty("compose.swing.render.on.graphics", "true")
            val panel = ComposePanel(
                renderSettings = RenderSettings.SwingGraphics()
            ).apply {
                isOpaque = false
                background = TRANSPARENT
            }
            val overlay = JWindow(ownerWindow).apply {
                background = TRANSPARENT
                setFocusableWindowState(false)
                // No Swing layer under the face may paint opaque:
                // root pane and content pane default to opaque.
                rootPane.isOpaque = false
                rootPane.background = TRANSPARENT
                (contentPane as? JComponent)?.apply {
                    isOpaque = false
                    background = TRANSPARENT
                }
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

    /** Face density changed (OS scale / interface scale): re-shape. */
    fun setDensity(density: Float) {
        val clamped = density.coerceIn(0.5f, 3f)
        if (clamped == densityScale) return
        densityScale = clamped
        sync()
    }

    /**
     * While a settings card or centre message is showing, its area
     * joins the window shape; otherwise the centre and right-middle
     * of the video are not part of the window at all.
     */
    fun setExpandedZones(cards: Boolean, centre: Boolean) {
        if (cards == expandedCards && centre == expandedCentre) return
        expandedCards = cards
        expandedCentre = centre
        sync()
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
        // Always shaped to the control zones (see class doc): the
        // centre is outside the window even where per-pixel
        // translucency claims to be supported but does not composite
        // over the native canvas. Re-shape only on a real change so
        // moves do not flicker the window.
        val shapeKey = "${bounds.width}x${bounds.height}@$densityScale/$expandedCards/$expandedCentre"
        if (shapeKey != appliedShapeKey) {
            runCatching {
                overlay.shape = shapeFor(bounds.width, bounds.height)
            }.onFailure { error ->
                // Shaping unsupported here: alpha compositing (the
                // offscreen panel) still carries transparency.
                SafeLog.w(TAG, "Video overlay shaping failed: ${error.message}")
            }
            appliedShapeKey = shapeKey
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
        overlayShapeZones(width, height, densityScale, expandedCards, expandedCentre)
            .forEach { zone -> area.add(Area(zone)) }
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
 * The control zones the overlay window is shaped to, in AWT px for a
 * face laid out at [density] dp/px. Sized from the real face:
 * identity/action pills top-left/top-right (the top centre is empty
 * spacer and stays outside the window), seek + transport + seek
 * preview + snapshot/resume notices along the bottom, and the
 * side-corner track buttons. The bare-video centre is in no zone, so
 * it is visible and clickable (through the canvas listeners) even if
 * alpha compositing fails entirely.
 *
 * [expandedCards] / [expandedCentre] add the areas only used while
 * a settings card or a centre message (buffering spinner, volume
 * flash, unplayable notice, subtitle drag preview) is showing: the
 * right card column and a centre block. Keeping them out of the
 * resting shape means a compositing
 * failure can never paint a permanent block over the
 * middle of the video; at worst it shows while a card is open.
 *
 * Generous on purpose — a zone that clips a pill is a broken
 * control, a slightly larger zone only covers a strip of video edge
 * in the compositing-failure case, and nothing at all when alpha
 * composites as intended.
 */
internal fun overlayShapeZones(
    width: Int,
    height: Int,
    density: Float = 1f,
    expandedCards: Boolean = false,
    expandedCentre: Boolean = false
): List<Rectangle> {
    if (width <= 0 || height <= 0) return emptyList()
    val scale = density.coerceIn(0.5f, 3f)
    fun dp(value: Int): Int = (value * scale).toInt().coerceAtLeast(1)

    val topHeight = minOf(dp(112), height)
    // Top pills live in the corners; leave a centre gap of at least
    // 96dp so the empty spacer between them is not window area.
    val topBlockWidth = minOf(dp(600), (width / 2 - dp(48)).coerceAtLeast(0))
    val bottomHeight = minOf(dp(280), height)
    val sideWidth = minOf(dp(84), width)
    val sideHeight = minOf(dp(176), height)
    val sideY = ((height - sideHeight) / 2).coerceAtLeast(0)

    val zones = mutableListOf(
        Rectangle(0, 0, topBlockWidth, topHeight),
        Rectangle(
            (width - topBlockWidth).coerceAtLeast(0), 0,
            topBlockWidth, topHeight
        ),
        Rectangle(
            0, (height - bottomHeight).coerceAtLeast(0),
            width, bottomHeight
        ),
        Rectangle(0, sideY, sideWidth, sideHeight),
        Rectangle(
            (width - sideWidth).coerceAtLeast(0), sideY,
            sideWidth, sideHeight
        )
    )
    if (expandedCards) {
        // Right card column (cards are at most 400dp wide plus the
        // face margin). Full height: the subtitle card is
        // centre-anchored, the rest bottom-anchored.
        val cardWidth = minOf(dp(440), width)
        zones += Rectangle(
            (width - cardWidth).coerceAtLeast(0), 0, cardWidth, height
        )
    }
    if (expandedCentre) {
        // Centre message block plus the subtitle drag strip, which
        // can sit anywhere down the middle of the video.
        val centreWidth = minOf(dp(560), width)
        val centreHeight = minOf(dp(240), height)
        zones += Rectangle(
            ((width - centreWidth) / 2).coerceAtLeast(0),
            ((height - centreHeight) / 2).coerceAtLeast(0),
            centreWidth, centreHeight
        )
        val stripWidth = minOf(dp(360), width)
        zones += Rectangle(
            ((width - stripWidth) / 2).coerceAtLeast(0), 0,
            stripWidth, height
        )
    }
    return zones
}
