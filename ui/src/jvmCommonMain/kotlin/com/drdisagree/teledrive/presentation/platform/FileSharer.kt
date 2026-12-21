package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What a share/copy-files hand-off actually did (2.1.9). The old
 * Unit return made every confirmation optimistic or absent: Share
 * log copied silently with no word at all, and copy-files said
 * "copied" even when the clipboard write failed. Callers now
 * toast FROM this result, never before it.
 */
sealed interface FileShareResult {
    /** [count] files reached the clipboard / share sheet. */
    data class Copied(val count: Int) : FileShareResult

    /** Nothing to copy (no existing local files). */
    data object Empty : FileShareResult

    /** The clipboard/share hand-off failed. */
    data object Failed : FileShareResult
}

/** Message kind a caller shows for a result, pure for tests. */
enum class ShareOutcomeMessage { COPIED, EMPTY, FAILED }

fun shareOutcomeMessage(result: FileShareResult): ShareOutcomeMessage =
    when (result) {
        is FileShareResult.Copied ->
            if (result.count > 0) {
                ShareOutcomeMessage.COPIED
            } else {
                ShareOutcomeMessage.EMPTY
            }
        FileShareResult.Empty -> ShareOutcomeMessage.EMPTY
        FileShareResult.Failed -> ShareOutcomeMessage.FAILED
    }

fun interface FileSharer {

    fun share(
        paths: List<String>,
        mimeType: String,
        chooserTitle: String
    ): FileShareResult
}

val LocalFileSharer = staticCompositionLocalOf<FileSharer> {
    error("FileSharer is not provided")
}
