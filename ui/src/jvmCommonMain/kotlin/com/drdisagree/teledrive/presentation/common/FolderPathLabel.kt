package com.drdisagree.teledrive.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_drive_root
import com.drdisagree.teledrive.resources.common_unknown_folder
import org.jetbrains.compose.resources.stringResource

/**
 * Full folder path ("Parent / Child") for a result row's location line,
 * or null when the folder no longer exists. Walks parents with a visited
 * set so a corrupt parent cycle can never loop forever.
 */
suspend fun FileRepository.folderPathOrNull(folderId: String): String? {
    var currentId: String? = folderId
    val visited = mutableSetOf<String>()
    val segments = mutableListOf<String>()
    while (currentId != null && visited.add(currentId)) {
        val folder = getFolder(currentId) ?: break
        segments += folder.name
        currentId = folder.parentId
    }
    return segments.asReversed().joinToString(" / ").takeIf { it.isNotBlank() }
}

/**
 * Location label for one file row: "Drive root" at the top level, the
 * folder path otherwise, "Unknown folder" if it vanished. Null while the
 * path is still loading, so rows never flash a wrong location.
 */
@Composable
fun rememberFolderLocation(
    folderId: String?,
    loadPath: suspend (String) -> String?
): String? {
    val driveRoot = stringResource(Res.string.common_drive_root)
    val unknownFolder = stringResource(Res.string.common_unknown_folder)
    var location by remember(folderId) { mutableStateOf<String?>(null) }
    LaunchedEffect(folderId) {
        location = if (folderId == null) {
            driveRoot
        } else {
            loadPath(folderId) ?: unknownFolder
        }
    }
    return location
}
