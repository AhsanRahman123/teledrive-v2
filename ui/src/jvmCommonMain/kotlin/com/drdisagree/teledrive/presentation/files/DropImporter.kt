package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_import_failed
import com.drdisagree.teledrive.resources.files_import_uploading
import com.drdisagree.teledrive.resources.files_import_uploading_failed

/**
 * Drag-and-drop upload for destinations that are not a folder (Home,
 * Gallery): dropped files import into [targetFolderId] (the drive root
 * by default) and queue for upload, exactly as a drop in Files does,
 * minus Files' folder-name conflict prompt — a name clash here merges
 * into the existing folder. Returns the summary to show, or null when
 * nothing was dropped.
 */
class DropImporter(
    private val fileImporter: FileImporter,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository
) {
    suspend fun import(uris: List<String>, targetFolderId: String? = null): UiText? {
        if (uris.isEmpty()) return null
        val sources = uris.flatMap { uri -> fileImporter.expand(uri) }
        var imported = 0
        var failed = 0
        for (source in sources) {
            val destination = fileRepository.resolveImportFolder(
                source.relativeFolder,
                targetFolderId
            )
            val file = fileImporter.import(source.reference)
            if (file == null) {
                failed++
                continue
            }
            val existing = fileRepository.findDuplicate(file.path)
            if (existing != null) {
                if (existing.folderId == destination ||
                    fileRepository.copyFiles(listOf(existing.id), destination)
                        is AppResult.Success
                ) {
                    imported++
                } else {
                    failed++
                }
                fileImporter.discard(file)
                continue
            }
            when (
                val result = fileRepository.importLocalFile(file.path, destination, file.name)
            ) {
                is AppResult.Success -> {
                    val drive = result.value
                    if (!drive.hasRemoteCopy) transferRepository.enqueueUpload(drive.id)
                    imported++
                }

                is AppResult.Failure -> {
                    fileImporter.discard(file)
                    failed++
                }
            }
        }
        return when {
            imported == 0 -> UiText.Resource(Res.string.files_import_failed)
            failed == 0 -> UiText.Resource(Res.string.files_import_uploading, imported)
            else -> UiText.Resource(
                Res.string.files_import_uploading_failed,
                imported,
                failed
            )
        }
    }
}
