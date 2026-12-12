package com.drdisagree.teledrive.desktop.window

/** Which edge/corner of an undecorated window is being dragged. */
internal enum class WindowResizeEdge {
    LEFT, RIGHT, TOP, BOTTOM, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

internal data class WindowRectDp(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

/**
 * New window rectangle after dragging [edge] by ([dxDp], [dyDp]).
 * Left/top drags move the origin and shrink/grow the size so the
 * opposite edge stays put; sizes never go below the minimums (and
 * the origin stops moving once the minimum is hit). Pure; pinned
 * by tests.
 */
internal fun resizedWindowRect(
    start: WindowRectDp,
    edge: WindowResizeEdge,
    dxDp: Float,
    dyDp: Float,
    minWidthDp: Float,
    minHeightDp: Float
): WindowRectDp {
    var x = start.x
    var y = start.y
    var width = start.width
    var height = start.height
    when (edge) {
        WindowResizeEdge.LEFT, WindowResizeEdge.TOP_LEFT,
        WindowResizeEdge.BOTTOM_LEFT -> {
            val newWidth = (start.width - dxDp).coerceAtLeast(minWidthDp)
            x = start.x + (start.width - newWidth)
            width = newWidth
        }

        WindowResizeEdge.RIGHT, WindowResizeEdge.TOP_RIGHT,
        WindowResizeEdge.BOTTOM_RIGHT -> {
            width = (start.width + dxDp).coerceAtLeast(minWidthDp)
        }

        else -> Unit
    }
    when (edge) {
        WindowResizeEdge.TOP, WindowResizeEdge.TOP_LEFT,
        WindowResizeEdge.TOP_RIGHT -> {
            val newHeight = (start.height - dyDp).coerceAtLeast(minHeightDp)
            y = start.y + (start.height - newHeight)
            height = newHeight
        }

        WindowResizeEdge.BOTTOM, WindowResizeEdge.BOTTOM_LEFT,
        WindowResizeEdge.BOTTOM_RIGHT -> {
            height = (start.height + dyDp).coerceAtLeast(minHeightDp)
        }

        else -> Unit
    }
    return WindowRectDp(x, y, width, height)
}

/** DWM system-backdrop value for a material (DWMSBT_*). */
internal fun dwmBackdropValue(
    material: com.drdisagree.teledrive.domain.model.WindowMaterial
): Int = when (material) {
    com.drdisagree.teledrive.domain.model.WindowMaterial.NONE -> 1
    com.drdisagree.teledrive.domain.model.WindowMaterial.MICA -> 2
    com.drdisagree.teledrive.domain.model.WindowMaterial.ACRYLIC -> 3
}
