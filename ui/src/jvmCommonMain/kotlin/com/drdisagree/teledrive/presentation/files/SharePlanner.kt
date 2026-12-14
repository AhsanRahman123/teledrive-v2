package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.core.telegram.TelegramMessageLink
import com.drdisagree.teledrive.domain.model.DriveFile
import java.io.File

/**
 * What Share will actually do for a selection, decided in one place
 * so Files, Collections and Gallery behave the same (side note 2:
 * Share on two videos did nothing — local paths were handed to a
 * silent clipboard copy, or the whole share was refused because one
 * file had no local copy).
 *
 * Rule: files that exist on this PC are shared as files; the rest
 * fall back to their Telegram links; anything with neither is named
 * as left out. Share always produces an outcome the caller can
 * announce — never silence.
 */
data class SharePlan(
    val localPaths: List<String>,
    val links: List<String>,
    val leftOutNames: List<String>,
    val mimeType: String
) {
    val isEmpty: Boolean get() = localPaths.isEmpty() && links.isEmpty()
}

fun planShare(files: List<DriveFile>): SharePlan {
    val local = mutableListOf<String>()
    val links = mutableListOf<String>()
    val leftOut = mutableListOf<String>()
    // Mixed folder+file selections can name a file twice (once
    // directly, once inside its folder): share it once.
    for (file in files.distinctBy { it.id }) {
        val path = file.localPath?.takeIf { File(it).isFile }
        val link = TelegramMessageLink.of(file.chatId, file.messageId)
        when {
            path != null -> local += path
            link != null -> links += link
            else -> leftOut += file.name
        }
    }
    return SharePlan(
        localPaths = local,
        links = links,
        leftOutNames = leftOut,
        mimeType = files.distinctBy { it.id }
            .map { it.mimeType }.distinct().singleOrNull() ?: "*/*"
    )
}

/** Item 1 remainder: Copy link for many files / any folder. */
data class LinkPlan(
    val links: List<String>,
    val leftOutNames: List<String>
) {
    val isEmpty: Boolean get() = links.isEmpty()
    val text: String get() = links.joinToString("\n")
}

/**
 * One t.me link per line, deduped (a file selected directly and via
 * its folder counts once), partial left-outs named — never a
 * whole-selection refusal because one file has no link yet.
 */
fun planLinks(files: List<DriveFile>): LinkPlan {
    val links = mutableListOf<String>()
    val leftOut = mutableListOf<String>()
    for (file in files.distinctBy { it.id }) {
        val link = TelegramMessageLink.of(file.chatId, file.messageId)
        if (link != null) {
            if (link !in links) links += link
        } else {
            leftOut += file.name
        }
    }
    return LinkPlan(links, leftOut)
}
