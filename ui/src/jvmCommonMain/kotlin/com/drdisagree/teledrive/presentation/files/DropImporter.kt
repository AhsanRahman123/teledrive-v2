package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.FileNameUtils
import com.drdisagree.teledrive.core.files.planImportSources
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.load
import com.drdisagree.teledrive.presentation.transfers.TransferEnqueueingState
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_import_failed
import com.drdisagree.teledrive.resources.files_import_uploading
import com.drdisagree.teledrive.resources.files_import_uploading_failed

/**
 * Drag-and-drop upload for destinations that are not a folder (Home,
 * Gallery): dropped files import into [targetFolderId] (the drive root
 * by default) and queue for upload, exactly as a drop in Files does,
 * Folder clashes merge as-is; duplicates upload anyway, never a
 * prompt (2026-12-21 rule). Returns the summary to show, or null when
 * nothing was dropped.
 */
class DropImporter(
    private val fileImporter: FileImporter,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository
) {
    suspend fun import(uris: List<String>, targetFolderId: String? = null): UiText? {
        if (uris.isEmpty()) return null
        val sources = planImportSources(uris.flatMap { uri -> fileImporter.expand(uri) })
        var imported = 0
        var failed = 0
        var emptyPlaceholders = 0
        val enqueueing = sources.count { !it.folderOnly }
        TransferEnqueueingState.add(enqueueing)
        try {
        for (source in sources) {
            if (source.folderOnly) {
                fileRepository.resolveImportFolder(source.relativeFolder, targetFolderId)
                continue
            }
            val destination = fileRepository.resolveImportFolder(
                source.relativeFolder,
                targetFolderId
            )
            val file = fileImporter.import(source.reference)
            if (file == null) {
                failed++
                continue
            }
            // Never block or dedupe on duplicates (2026-12-21):
            // always upload a brand-new copy; name clash keeps both.
            val taken = fileRepository.fileNamesIn(destination)
                .mapTo(mutableSetOf()) { it.lowercase() }
            var displayName = file.name
            if (displayName.lowercase() in taken) {
                displayName = FileNameUtils.uniqueName(displayName) {
                    it.lowercase() in taken
                }
            }
            when (
                val result = fileRepository.importLocalFileAsNew(
                    file.path, destination, displayName
                )
            ) {
                is AppResult.Success -> {
                    val drive = result.value
                    when {
                        // Zero-byte placeholder: kept in the
                        // folder list, never queued (Telegram
                        // cannot store a 0-byte file).
                        drive.sizeBytes == 0L -> emptyPlaceholders++
                        else -> {
                            if (!drive.hasRemoteCopy) {
                                transferRepository.enqueueUpload(drive.id)
                            }
                            imported++
                        }
                    }
                }

                is AppResult.Failure -> {
                    fileImporter.discard(file)
                    failed++
                }
            }
        }
        val base = when {
            imported == 0 && emptyPlaceholders > 0 && failed == 0 ->
                UiText.Plain(emptyPlaceholderText(emptyPlaceholders))
            imported == 0 -> UiText.Resource(Res.string.files_import_failed)
            failed == 0 -> UiText.Resource(Res.string.files_import_uploading, imported)
            else -> UiText.Resource(
                Res.string.files_import_uploading_failed,
                imported,
                failed
            )
        }
        return if (emptyPlaceholders > 0 && imported > 0) {
            UiText.Plain(
                base.load() + ". " +
                    emptyPlaceholderText(emptyPlaceholders)
            )
        } else {
            base
        }
        } finally {
            TransferEnqueueingState.add(-enqueueing)
        }
    }
}
