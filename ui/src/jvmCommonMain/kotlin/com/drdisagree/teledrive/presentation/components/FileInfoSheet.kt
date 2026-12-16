package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.window.Dialog
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.info_added
import com.drdisagree.teledrive.resources.info_backup
import com.drdisagree.teledrive.resources.info_backup_done
import com.drdisagree.teledrive.resources.info_backup_failed
import com.drdisagree.teledrive.resources.info_backup_none
import com.drdisagree.teledrive.resources.info_backup_queued
import com.drdisagree.teledrive.resources.info_backup_uploading
import com.drdisagree.teledrive.resources.info_created
import com.drdisagree.teledrive.resources.info_duration
import com.drdisagree.teledrive.resources.info_encrypted
import com.drdisagree.teledrive.resources.info_extension
import com.drdisagree.teledrive.resources.info_folder_path
import com.drdisagree.teledrive.resources.info_local_copy
import com.drdisagree.teledrive.resources.info_modified
import com.drdisagree.teledrive.resources.info_no
import com.drdisagree.teledrive.resources.info_path
import com.drdisagree.teledrive.resources.info_resolution
import com.drdisagree.teledrive.resources.info_sha256
import com.drdisagree.teledrive.resources.info_sha256_check
import com.drdisagree.teledrive.resources.info_sha256_compute
import com.drdisagree.teledrive.resources.info_sha256_computed
import com.drdisagree.teledrive.resources.info_sha256_match
import com.drdisagree.teledrive.resources.info_sha256_mismatch
import com.drdisagree.teledrive.resources.info_sha256_none
import com.drdisagree.teledrive.resources.info_sha256_parts
import com.drdisagree.teledrive.resources.info_size
import com.drdisagree.teledrive.resources.info_type
import com.drdisagree.teledrive.resources.info_yes
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileHashInfo
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.platform.LocalFileRevealer
import java.util.Locale

/**
 * Properties (spec §3.5): a bottom sheet on Android; on desktop the
 * same facts in a dialog window — the PC form of the surface.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileInfoSheet(
    file: DriveFile,
    folderPath: String? = null,
    hashInfo: FileHashInfo? = null,
    computedHash: String? = null,
    onComputeHash: () -> Unit = {},
    onDismiss: () -> Unit
) {
    if (LocalAndroidLayout.current) {
        ModalBottomSheet(onDismissRequest = onDismiss) {
            FileInfoContent(file, folderPath, hashInfo, computedHash, onComputeHash, onDismiss)
        }
    } else {
        Dialog(onDismissRequest = onDismiss) {
            Surface(
                shape = MaterialTheme.shapes.large,
                tonalElevation = 6.dp
            ) {
                FileInfoContent(file, folderPath, hashInfo, computedHash, onComputeHash, onDismiss)
            }
        }
    }
}

@Composable
private fun FileInfoContent(
    file: DriveFile,
    folderPath: String?,
    hashInfo: FileHashInfo?,
    computedHash: String?,
    onComputeHash: () -> Unit,
    onDismiss: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .widthIn(min = 320.dp, max = 560.dp)
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            text = file.name,
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(16.dp))

        folderPath?.takeIf { it.isNotBlank() }?.let { path ->
            InfoRow(stringResource(Res.string.info_folder_path), path)
        }
        InfoRow(stringResource(Res.string.info_size), Formatters.bytes(file.sizeBytes))
        InfoRow(stringResource(Res.string.info_type), file.mimeType)
        file.extension.takeIf { it.isNotEmpty() }?.let {
            InfoRow(stringResource(Res.string.info_extension), it.uppercase(Locale.ROOT))
        }
        if (file.width != null && file.height != null) {
            InfoRow(stringResource(Res.string.info_resolution), "${file.width} × ${file.height}")
        }
        file.durationMs?.let {
            InfoRow(
                stringResource(Res.string.info_duration),
                Formatters.duration(it)
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 12.dp))

        InfoRow(stringResource(Res.string.info_created), Formatters.dateTime(file.createdAt))
        InfoRow(stringResource(Res.string.info_modified), Formatters.dateTime(file.modifiedAt))
        InfoRow(stringResource(Res.string.info_added), Formatters.dateTime(file.addedAt))

        HorizontalDivider(Modifier.padding(vertical = 12.dp))

        InfoRow(
            stringResource(Res.string.info_backup),
            when (file.backupState) {
                BackupState.BACKED_UP -> stringResource(Res.string.info_backup_done)
                BackupState.UPLOADING -> stringResource(Res.string.info_backup_uploading)
                BackupState.QUEUED -> stringResource(Res.string.info_backup_queued)
                BackupState.FAILED -> stringResource(Res.string.info_backup_failed)
                BackupState.NONE -> stringResource(Res.string.info_backup_none)
            }
        )
        InfoRow(
            stringResource(Res.string.info_local_copy),
            stringResource(if (file.hasLocalCopy) Res.string.info_yes else Res.string.info_no)
        )
        InfoRow(
            stringResource(Res.string.info_encrypted),
            stringResource(if (file.isEncrypted) Res.string.info_yes else Res.string.info_no)
        )
        file.localPath?.let { localPath ->
            InfoRow("Local location", localPath, monospace = true)
            val revealer = LocalFileRevealer.current
            if (revealer != null) {
                TextButton(onClick = { revealer.reveal(localPath) }) {
                    Text("Open local file location")
                }
            }
        }
        // ID rows (old app): the exact identifiers support/debug needs.
        InfoRow("File ID", file.id, monospace = true)
        file.chatId?.let { InfoRow("Storage chat ID", it.toString(), monospace = true) }
        file.messageId?.let {
            InfoRow("Telegram message ID", it.toString(), monospace = true)
        }
        file.remoteFileId?.let {
            InfoRow("Remote file ID", it, monospace = true)
        }

        HorizontalDivider(Modifier.padding(vertical = 12.dp))

        // The SHA-256 surface (§3.5): a recorded whole-file hash is
        // shown as recorded; a multipart file reports its per-part
        // availability honestly; a file with neither says so plainly.
        // Nothing here is ever invented — a hash appears only when it
        // was recorded or is computed on the local copy below.
        val recorded = file.contentHash ?: hashInfo?.wholeFileHash
        if (recorded != null) {
            InfoRow(
                stringResource(Res.string.info_sha256),
                recorded,
                monospace = true
            )
        }
        if (hashInfo?.isMultipart == true) {
            InfoRow(
                stringResource(Res.string.info_sha256),
                stringResource(
                    Res.string.info_sha256_parts,
                    hashInfo.hashedParts,
                    hashInfo.totalParts
                )
            )
        }
        if (recorded == null && hashInfo?.isMultipart != true) {
            InfoRow(
                stringResource(Res.string.info_sha256),
                stringResource(Res.string.info_sha256_none)
            )
        }
        if (file.hasLocalCopy) {
            if (computedHash == null) {
                TextButton(onClick = onComputeHash) {
                    Text(stringResource(Res.string.info_sha256_compute))
                }
            } else {
                InfoRow(
                    stringResource(Res.string.info_sha256_computed),
                    computedHash,
                    monospace = true
                )
                if (recorded != null) {
                    InfoRow(
                        stringResource(Res.string.info_sha256_check),
                        stringResource(
                            if (computedHash.equals(recorded, ignoreCase = true)) {
                                Res.string.info_sha256_match
                            } else {
                                Res.string.info_sha256_mismatch
                            }
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, monospace: Boolean = false) {
    // IDs/hashes/paths carry a copy button instead of a raw dump
    // he has to select by hand (2.1.6 verdict).
    val clipboard = LocalClipboardManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(end = 16.dp)
                .weight(0.35f)
        )
        Text(
            text = value,
            style = if (monospace) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            modifier = Modifier.weight(0.65f)
        )
        if (monospace) {
            IconButton(
                onClick = { clipboard.setText(AnnotatedString(value)) }
            ) {
                Icon(
                    Icons.Filled.ContentCopy,
                    contentDescription = "Copy $label"
                )
            }
        }
    }
}
