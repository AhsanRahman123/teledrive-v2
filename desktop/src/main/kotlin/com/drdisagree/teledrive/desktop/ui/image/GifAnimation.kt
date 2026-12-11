package com.drdisagree.teledrive.desktop.ui.image

import java.awt.AlphaComposite
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import javax.imageio.metadata.IIOMetadataNode
import javax.imageio.stream.ImageInputStream

/**
 * Animated GIF playback for the image viewer (field-test problem
 * 13, 2026-12-11: an 18.9 MB GIF opened static, small and
 * off-centre, while the phone animated it even zoomed).
 *
 * Root cause: the Coil/Skia still-image path decodes one frame —
 * and for the many GIFs whose frames are sub-rectangles of the
 * logical canvas, that frame is a small patch, not the picture.
 * This decoder composites every frame onto the GIF's logical
 * canvas (honouring frame offsets and disposal methods), so each
 * shown frame is the full picture, centred by the same transform
 * math as a still image; zooming keeps animating because the
 * bitmap swaps inside the transformed box.
 *
 * Frames are decoded one at a time and the file is re-read on
 * loop, so a huge GIF costs one canvas of memory, not every
 * frame. The canvas is capped at [MAX_CANVAS_DIMENSION] on its
 * long side — sharp past 100% on a 1080p screen, bounded on an
 * 8 GB PC.
 */
class GifFrameSource private constructor(
    private val openStream: () -> ImageInputStream?
) {
    /** Logical canvas size (before the decode cap), once known. */
    var canvasWidth: Int = 0
        private set
    var canvasHeight: Int = 0
        private set

    private var reader: ImageReader? = null
    private var stream: ImageInputStream? = null
    private var frameIndex: Int = 0
    private var frameCount: Int = -1

    /** Frames in the animation once the reader is open; -1 unknown. */
    val knownFrameCount: Int get() = frameCount
    private var canvas: BufferedImage? = null
    private var scale: Float = 1f
    private var previousCanvas: BufferedImage? = null
    private var pendingDisposal: String = DISPOSAL_NONE
    private var pendingRect: IntArray? = null

    data class Frame(val image: BufferedImage, val delayMs: Long)

    /**
     * The next composited frame, or null when the animation is
     * exhausted (call [reset] to loop) or undecodable. A
     * single-frame GIF yields its one frame, then null.
     */
    fun nextFrame(): Frame? {
        val activeReader = reader ?: openReader() ?: return null
        if (frameCount in 0..frameIndex) return null
        return runCatching {
            val raw = activeReader.read(frameIndex) ?: return null
            val meta = frameMetadata(activeReader, frameIndex)
            val logicalWidth = canvasWidth.takeIf { it > 0 } ?: raw.width
            val logicalHeight = canvasHeight.takeIf { it > 0 } ?: raw.height
            val surface = canvas ?: BufferedImage(
                scaled(logicalWidth), scaled(logicalHeight),
                BufferedImage.TYPE_INT_ARGB
            ).also { canvas = it }

            // Apply the previous frame's disposal before drawing.
            when (pendingDisposal) {
                DISPOSAL_BACKGROUND -> pendingRect?.let { rect ->
                    val g = surface.createGraphics()
                    g.composite = AlphaComposite.Clear
                    g.fillRect(rect[0], rect[1], rect[2], rect[3])
                    g.dispose()
                }
                DISPOSAL_PREVIOUS -> previousCanvas?.let { saved ->
                    val g = surface.createGraphics()
                    g.composite = AlphaComposite.Src
                    g.drawImage(saved, 0, 0, null)
                    g.dispose()
                }
            }
            previousCanvas = if (meta.disposal == DISPOSAL_PREVIOUS) {
                copyOf(surface)
            } else {
                null
            }

            val left = scaled(meta.left)
            val top = scaled(meta.top)
            val width = scaled(raw.width).coerceAtLeast(1)
            val height = scaled(raw.height).coerceAtLeast(1)
            val g = surface.createGraphics()
            g.drawImage(raw, left, top, width, height, null)
            g.dispose()

            pendingDisposal = meta.disposal
            pendingRect = intArrayOf(left, top, width, height)
            frameIndex++
            Frame(copyOf(surface), meta.delayMs)
        }.getOrNull()
    }

    /** Rewind to the first frame for the next loop. */
    fun reset() {
        closeReader()
        frameIndex = 0
        canvas = null
        previousCanvas = null
        pendingDisposal = DISPOSAL_NONE
        pendingRect = null
    }

    fun close() = closeReader()

    private fun closeReader() {
        runCatching { reader?.dispose() }
        runCatching { stream?.close() }
        reader = null
        stream = null
    }

    private fun openReader(): ImageReader? {
        val input = openStream() ?: return null
        val readers = ImageIO.getImageReadersByFormatName("gif")
        if (!readers.hasNext()) {
            runCatching { input.close() }
            return null
        }
        val gifReader = readers.next()
        gifReader.input = input
        stream = input
        reader = gifReader
        frameCount = runCatching { gifReader.getNumImages(true) }.getOrDefault(-1)
        readLogicalSize(gifReader)
        if (canvasWidth <= 0 || canvasHeight <= 0) {
            // No logical-screen descriptor: the first frame's size
            // is the canvas (header only, no decode).
            canvasWidth = runCatching { gifReader.getWidth(0) }.getOrDefault(0)
            canvasHeight = runCatching { gifReader.getHeight(0) }.getOrDefault(0)
        }
        if (canvasWidth <= 0 || canvasHeight <= 0) {
            closeReader()
            return null
        }
        val longest = maxOf(canvasWidth, canvasHeight)
        scale = if (longest > MAX_CANVAS_DIMENSION) {
            MAX_CANVAS_DIMENSION.toFloat() / longest
        } else {
            1f
        }
        return gifReader
    }

    private fun readLogicalSize(gifReader: ImageReader) {
        val metadata = runCatching { gifReader.streamMetadata }.getOrNull() ?: return
        val root = runCatching {
            metadata.getAsTree("javax_imageio_gif_stream_1.0") as? IIOMetadataNode
        }.getOrNull() ?: return
        val descriptor = root.childNamed("LogicalScreenDescriptor") ?: return
        canvasWidth = descriptor.intAttribute("logicalScreenWidth")
        canvasHeight = descriptor.intAttribute("logicalScreenHeight")
    }

    private data class FrameMeta(
        val left: Int,
        val top: Int,
        val delayMs: Long,
        val disposal: String
    )

    private fun frameMetadata(gifReader: ImageReader, index: Int): FrameMeta {
        val metadata = runCatching { gifReader.getImageMetadata(index) }.getOrNull()
        val root = metadata?.let {
            runCatching {
                it.getAsTree("javax_imageio_gif_image_1.0") as? IIOMetadataNode
            }.getOrNull()
        }
        val descriptor = root?.childNamed("ImageDescriptor")
        val control = root?.childNamed("GraphicControlExtension")
        // Delay is in hundredths of a second. Browsers clamp the
        // 0/1-hundredth values encoders write for "as fast as
        // possible" to 100 ms; anything else is honoured, with a
        // floor so a pathological GIF cannot spin the UI.
        val delayHundredths = control?.intAttribute("delayTime") ?: 0
        val delayMs = when {
            delayHundredths <= 1 -> 100L
            else -> (delayHundredths * 10L).coerceAtLeast(MIN_FRAME_DELAY_MS)
        }
        return FrameMeta(
            left = descriptor?.intAttribute("imageLeftPosition") ?: 0,
            top = descriptor?.intAttribute("imageTopPosition") ?: 0,
            delayMs = delayMs,
            disposal = control?.getAttribute("disposalMethod") ?: DISPOSAL_NONE
        )
    }

    private fun scaled(value: Int): Int =
        (value * scale).toInt().coerceAtLeast(if (value > 0) 1 else 0)

    private fun copyOf(image: BufferedImage): BufferedImage {
        val copy = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_ARGB)
        val g = copy.createGraphics()
        g.composite = AlphaComposite.Src
        g.drawImage(image, 0, 0, null)
        g.dispose()
        return copy
    }

    companion object {
        const val MAX_CANVAS_DIMENSION: Int = 2048
        const val MIN_FRAME_DELAY_MS: Long = 20L
        private const val DISPOSAL_NONE = "none"
        private const val DISPOSAL_BACKGROUND = "restoreToBackgroundColor"
        private const val DISPOSAL_PREVIOUS = "restoreToPrevious"

        /**
         * A frame source for an image model ([File], path or
         * bytes), or null when the model is not a GIF at all.
         * Detection is by magic bytes where they can be read, so
         * a mislabelled extension still animates and a renamed
         * still image is never sent down this path.
         */
        fun forModel(model: Any): GifFrameSource? = when (model) {
            is ByteArray -> if (isGifMagic(model)) {
                GifFrameSource { ImageIO.createImageInputStream(ByteArrayInputStream(model)) }
            } else {
                null
            }
            is File -> if (hasGifMagic(model)) {
                GifFrameSource { ImageIO.createImageInputStream(model) }
            } else {
                null
            }
            is String -> forModel(File(model))
            else -> null
        }

        /** Cheap pre-check for the viewer: mime, name, or magic. */
        fun looksLikeGif(mimeType: String, fileName: String, model: Any): Boolean =
            mimeType.equals("image/gif", ignoreCase = true) ||
                fileName.endsWith(".gif", ignoreCase = true) ||
                forModel(model) != null

        fun isGifMagic(bytes: ByteArray): Boolean =
            bytes.size >= 6 &&
                (String(bytes, 0, 6, Charsets.US_ASCII) == "GIF87a" ||
                    String(bytes, 0, 6, Charsets.US_ASCII) == "GIF89a")

        private fun hasGifMagic(file: File): Boolean = runCatching {
            file.inputStream().use { input ->
                isGifMagic(input.readNBytes(6))
            }
        }.getOrDefault(false)
    }
}

private fun IIOMetadataNode.childNamed(name: String): IIOMetadataNode? {
    val children = childNodes
    for (i in 0 until children.length) {
        val child = children.item(i) as? IIOMetadataNode ?: continue
        if (child.nodeName == name) return child
    }
    return null
}

private fun IIOMetadataNode.intAttribute(name: String): Int =
    getAttribute(name)?.toIntOrNull() ?: 0
