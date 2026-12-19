package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.core.telegram.TelegramMessageLink
import com.drdisagree.teledrive.domain.model.DriveFile
import java.io.File

/**
 * What Share and Copy link will actually do for a selection, decided
 * in one place so Files, Gallery, Collections, Search, Trash and
 * preview behave the same.
 *
 * His rule (slice 3, D05/D30/D31): Share ALWAYS copies the link —
 * every surface, downloaded or not, trashed or not. A local copy
 * never wins over the link and links are never dropped because
 * another selected file happens to be local. The left-out list
 * names only files that truly have no link yet, so the partial
 * toast can never lie. Copying the local files themselves is a
 * separate action, labelled exactly "Copy files" ([planCopyFiles]).
 */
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

/** Share is Copy link under its own name: same plan, every surface. */
fun planShare(files: List<DriveFile>): LinkPlan = planLinks(files)

/**
 * The separate "Copy files" action: existing local copies only, as
 * a clipboard file list for Explorer. Files without a local copy on
 * this PC are named left out; there is no link fallback here, just
 * as Share has no file fallback.
 */
data class CopyFilesPlan(
    val localPaths: List<String>,
    val leftOutNames: List<String>,
    val mimeType: String
) {
    val isEmpty: Boolean get() = localPaths.isEmpty()
}

fun planCopyFiles(files: List<DriveFile>): CopyFilesPlan {
    val local = mutableListOf<String>()
    val leftOut = mutableListOf<String>()
    for (file in files.distinctBy { it.id }) {
        val path = file.localPath?.takeIf { File(it).isFile }
        if (path != null) {
            if (path !in local) local += path
        } else {
            leftOut += file.name
        }
    }
    return CopyFilesPlan(
        localPaths = local,
        leftOutNames = leftOut,
        mimeType = files.distinctBy { it.id }
            .map { it.mimeType }.distinct().singleOrNull() ?: "*/*"
    )
}
