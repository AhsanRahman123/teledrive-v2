package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.app_no_results
import com.drdisagree.teledrive.resources.palette_hint
import org.jetbrains.compose.resources.stringResource

/**
 * One named shell command in the single registry the palette reads
 * (spec Part 2: every command by name, one registry underneath the
 * Ctrl+K / Ctrl+Shift+P surfaces). Callers build the list where the
 * actions actually live; the palette only searches and runs them.
 */
data class ShellCommand(
    val id: String,
    val label: String,
    val shortcutLabel: String? = null,
    val run: () -> Unit
)

@Composable
fun CommandPalette(
    commands: List<ShellCommand>,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val filtered = remember(query, commands) {
        if (query.isBlank()) commands
        else commands.filter { it.label.contains(query, ignoreCase = true) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            // Fixed engaged width (A6/R3): the old widthIn hugged the
            // longest label, so the palette changed width while typing.
            val paletteWidth = minOf(520.dp, windowWidthDp() - 32.dp)
                .coerceAtLeast(280.dp)
            Column(modifier = Modifier.width(paletteWidth).padding(12.dp)) {
                AppSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(Res.string.palette_hint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                                filtered.firstOrNull()?.let { command ->
                                    onDismiss()
                                    command.run()
                                }
                                true
                            } else {
                                false
                            }
                        }
                )
                Spacer(Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(Res.string.app_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                val paletteListState = rememberLazyListState()
                VerticalScrollbarMirror(
                    scrollbar = { DesktopVerticalScrollbar(state = paletteListState) }
                ) {
                LazyColumn(
                    state = paletteListState,
                    modifier = Modifier.heightIn(max = dialogListMaxHeight(fraction = 0.55f))
                ) {
                    items(filtered, key = { it.id }) { command ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    command.run()
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = command.label,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            command.shortcutLabel?.let { shortcut ->
                                Text(
                                    text = shortcut,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                }
                }
            }
        }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
