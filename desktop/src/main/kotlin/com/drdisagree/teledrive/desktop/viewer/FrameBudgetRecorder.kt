package com.drdisagree.teledrive.desktop.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos

/**
 * Feeds [FrameBudgetMonitor] from the window's frame clock. One instance lives in the
 * shell (see `Main`); it records the interval between consecutive frames for as long as
 * the window content is composed, and stops with it.
 */
@Composable
fun FrameBudgetRecorder(monitor: FrameBudgetMonitor) {
    LaunchedEffect(monitor) {
        var lastFrameNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos >= 0) {
                    monitor.recordFrame(frameNanos - lastFrameNanos)
                }
                lastFrameNanos = frameNanos
            }
        }
    }
}
