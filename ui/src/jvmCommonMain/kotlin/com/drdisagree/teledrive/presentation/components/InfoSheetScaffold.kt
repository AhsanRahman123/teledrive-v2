package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_close
import org.jetbrains.compose.resources.stringResource

/**
 * One geometry for the info/properties sheets (empty-space audit
 * A9/R3/R5, 2026-12-24): title pinned at the top, Close pinned at
 * the bottom right — never inside the scroll, never missing (Folder
 * info had no Close at all) — body scrolls between them under a
 * window-fraction cap with a mirroring scrollbar, and the sheet is
 * wide enough on desktop for paths/hashes to breathe. Short content
 * hugs; nothing stretches to fill the window.
 */
@Composable
fun InfoSheetScaffold(
    title: String,
    onDismiss: () -> Unit,
    body: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 320.dp, max = 720.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(16.dp))
        val scrollState = rememberScrollState()
        VerticalScrollbarMirror(
            scrollbar = { DesktopVerticalScrollbar(state = scrollState) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = dialogContentMaxHeight())
                    .verticalScroll(scrollState)
                    .padding(end = 14.dp),
                content = body
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_close))
            }
        }
    }
}
