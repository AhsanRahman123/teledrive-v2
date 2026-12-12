package com.drdisagree.teledrive.presentation.common

import com.drdisagree.teledrive.core.files.ZipCompressor
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_compress_done
import com.drdisagree.teledrive.resources.files_compress_failed
import com.drdisagree.teledrive.resources.files_compress_fetch_progress
import com.drdisagree.teledrive.resources.files_compress_fetching
import com.drdisagree.teledrive.resources.files_compress_left_out
import com.drdisagree.teledrive.resources.files_compress_working
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Compress to zip, shared by every surface that can select files
 * (Files first, then Collection/Search/Gallery — the named 2.1.2
 * remainder). Files without a local copy are fetched first through
 * the ordinary download queue; every stage says what it is doing:
 * fetching with ready counts, compressing, done/failed, and exactly
 * which files were left out and why the wait ended. One bad fetch
 * never wedges the compress.
 *
 * Returns the finished archive in [cacheDir] for the caller to
 * import/upload through its own path, or null when nothing could
 * be compressed (the reason was already emitted).
 */
suspend fun compressFilesToZip(
    ids: List<String>,
    fileRepository: FileRepository,
    transferRepository: TransferRepository,
    cacheDir: File,
    emit: (UiText) -> Unit
): File? {
    if (ids.isEmpty()) return null
    var files = fileRepository.getFiles(ids)
    fun ready(list: List<DriveFile>) =
        list.filter { it.localPath != null && File(it.localPath!!).isFile }
    var local = ready(files)
    val missing = files - local.toSet()
    if (missing.isNotEmpty()) {
        emit(UiText.Resource(Res.string.files_compress_fetching, missing.size))
        for (file in missing) {
            transferRepository.enqueueDownload(file.id, priority = 10)
        }
        var announced = local.size
        val deadline = System.currentTimeMillis() + COMPRESS_FETCH_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            files = fileRepository.getFiles(ids)
            local = ready(files)
            if (local.size > announced) {
                announced = local.size
                emit(
                    UiText.Resource(
                        Res.string.files_compress_fetch_progress,
                        local.size, files.size
                    )
                )
            }
            if (local.size == files.size) break
            val stillFetching = (files - local.toSet()).any { file ->
                transferRepository.observeActiveForFile(file.id).first() != null
            }
            if (!stillFetching) break
            delay(1_000)
        }
        files = fileRepository.getFiles(ids)
        local = ready(files)
    }
    val leftOut = files - local.toSet()
    if (local.isEmpty()) {
        emit(UiText.Resource(Res.string.files_compress_failed))
        if (leftOut.isNotEmpty()) {
            emit(
                UiText.Resource(
                    Res.string.files_compress_left_out,
                    leftOut.size,
                    leftOut.joinToString(", ") { it.name }
                )
            )
        }
        return null
    }
    if (leftOut.isNotEmpty()) {
        emit(
            UiText.Resource(
                Res.string.files_compress_left_out,
                leftOut.size,
                leftOut.joinToString(", ") { it.name }
            )
        )
    }
    emit(UiText.Resource(Res.string.files_compress_working, local.size))
    val archiveName = if (local.size == 1) {
        "${local.first().name.substringBeforeLast('.', local.first().name)}.zip"
    } else {
        "Archive.zip"
    }
    val target = File(cacheDir, "compress-${System.currentTimeMillis()}")
        .apply { mkdirs() }
        .resolve(archiveName)
    val failures = withContext(Dispatchers.IO) {
        ZipCompressor.zip(local.map { File(it.localPath!!) to it.name }, target)
    }
    if (failures.isNotEmpty()) {
        emit(
            UiText.Resource(
                Res.string.files_compress_left_out,
                failures.size,
                failures.joinToString(", ")
            )
        )
    }
    return if (target.isFile && target.length() > 0) {
        emit(UiText.Resource(Res.string.files_compress_done, archiveName))
        target
    } else {
        emit(UiText.Resource(Res.string.files_compress_failed))
        null
    }
}

private const val COMPRESS_FETCH_TIMEOUT_MS: Long = 30L * 60 * 1000
