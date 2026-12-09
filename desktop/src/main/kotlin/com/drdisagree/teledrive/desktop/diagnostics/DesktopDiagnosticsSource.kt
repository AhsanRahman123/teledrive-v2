package com.drdisagree.teledrive.desktop.diagnostics

import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.logging.DebugLogRecorder
import com.drdisagree.teledrive.desktop.viewer.FrameBudgetMonitor
import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSnapshot
import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSource
import com.drdisagree.teledrive.domain.diagnostics.StorageUse
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Desktop diagnostics (spec §3.7): the Phase 2 frame-budget monitor's
 * snapshot, the app's storage use on disk, and the tail of the
 * sanitised debug log.
 */
class DesktopDiagnosticsSource(
    private val frameBudgetMonitor: FrameBudgetMonitor,
    private val storagePaths: AppStoragePaths,
    private val debugLogRecorder: DebugLogRecorder
) : DiagnosticsSource {

    override suspend fun snapshot(): DiagnosticsSnapshot = withContext(Dispatchers.IO) {
        val frame = frameBudgetMonitor.snapshot()
        val frameSummary = buildString {
            appendLine("  frames: ${frame.totalFrames}")
            appendLine("  long frames (>25 ms): ${frame.longFrames} " +
                    "(${"%.2f".format(frame.longFrameRatio * 100)}%)")
            appendLine("  very long frames (>100 ms): ${frame.veryLongFrames}")
            append("  worst frame: ${frame.worstFrameNanos / 1_000_000} ms")
        }
        DiagnosticsSnapshot(
            frameSummary = frameSummary,
            storage = listOf(
                StorageUse("App data", directorySize(storagePaths.filesDir)),
                StorageUse("Cache", directorySize(storagePaths.cacheDir))
            ),
            recentLogLines = debugLogRecorder.export()
                ?.readLines()
                ?.takeLast(LOG_TAIL_LINES)
                .orEmpty()
        )
    }

    private fun directorySize(dir: File): Long =
        if (!dir.exists()) 0L else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private companion object {
        const val LOG_TAIL_LINES = 40
    }
}
