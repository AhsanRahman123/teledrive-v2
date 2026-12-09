package com.drdisagree.teledrive.core.files

import com.drdisagree.teledrive.core.logging.DebugLogRecorder
import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSnapshot
import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSource
import com.drdisagree.teledrive.domain.diagnostics.StorageUse
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android diagnostics (spec §3.7): storage use and the sanitised log
 * tail. The frame-budget monitor is a desktop-player instrument, so
 * the frame summary stays unavailable here and the report says so.
 */
class AndroidDiagnosticsSource(
    private val storagePaths: AppStoragePaths,
    private val debugLogRecorder: DebugLogRecorder
) : DiagnosticsSource {

    override suspend fun snapshot(): DiagnosticsSnapshot = withContext(Dispatchers.IO) {
        DiagnosticsSnapshot(
            frameSummary = null,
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
