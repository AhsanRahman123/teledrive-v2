package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.files.DocumentKind
import com.drdisagree.teledrive.desktop.resources.document_no_viewer
import com.drdisagree.teledrive.desktop.ui.OpenExternallyState
import com.drdisagree.teledrive.domain.model.DriveFile
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes

/**
 * The honest state for a document kind with no in-app engine yet
 * (CBR/CBT/CB7, MOBI, CHM, DjVu, XPS): one plain line naming the kind,
 * plus the shared open-externally state (file size + open-with-system-app
 * button) — never a dead page. A caller-supplied [snackbarHostState] is
 * used when the surface has one; otherwise a local host is rendered.
 */
@Composable
fun DocumentUnavailableState(
    file: DriveFile,
    path: String,
    kind: DocumentKind,
    snackbarHostState: SnackbarHostState? = null,
    modifier: Modifier = Modifier
) {
    val host = snackbarHostState ?: remember { SnackbarHostState() }
    Box(modifier = modifier.fillMaxSize()) {
        OpenExternallyState(
            icon = Icons.Outlined.Description,
            file = file,
            path = path,
            snackbarHostState = host
        )
        Text(
            text = stringResource(DesktopRes.string.document_no_viewer, kind.name),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.TopCenter).padding(24.dp)
        )
        if (snackbarHostState == null) {
            com.drdisagree.teledrive.presentation.components
                .BottomBarSnackbarHost(
                hostState = host,
                applyInset = false,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
