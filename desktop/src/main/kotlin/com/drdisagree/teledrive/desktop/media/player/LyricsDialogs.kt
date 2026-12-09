package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.LyricLine
import com.drdisagree.teledrive.desktop.media.player.audio.LyricWord
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsDocument
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsKind
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsParser
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsResolution
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSearchHit
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSelector
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsService
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceIds
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceStatus
import com.drdisagree.teledrive.presentation.common.Formatters
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The per-song source picker (spec §7.2, Pranto's video): every source
 * with what it has for THIS song — word-by-word, synced, plain, not
 * found — and picking one makes it this song's source, remembered.
 */
@Composable
internal fun LyricsSourcePickerDialog(
    resolution: LyricsResolution?,
    currentSourceId: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .background2()
                .padding(20.dp)
        ) {
            Text("Lyrics source for this song", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            PickerRow(
                label = "Automatic (best match)",
                detail = "Synced beats plain; word-by-word preferred",
                selected = currentSourceId == null,
                enabled = true,
                onClick = { onPick(null) }
            )
            if (resolution?.perSource?.containsKey(LyricsSourceIds.LOCAL) == true) {
                PickerRow(
                    label = LyricsSourceIds.label(LyricsSourceIds.LOCAL),
                    detail = LyricsSelector.kindLabel(resolution.perSource[LyricsSourceIds.LOCAL]),
                    selected = currentSourceId == LyricsSourceIds.LOCAL,
                    enabled = true,
                    onClick = { onPick(LyricsSourceIds.LOCAL) }
                )
            }
            LyricsSourceIds.DEFAULT_ORDER.forEach { sourceId ->
                val document = resolution?.perSource?.get(sourceId)
                val status = resolution?.statuses?.get(sourceId)
                val detail = when (status) {
                    LyricsSourceStatus.FOUND -> LyricsSelector.kindLabel(document)
                    LyricsSourceStatus.NOT_FOUND -> "Not found"
                    LyricsSourceStatus.UNAVAILABLE -> "Not in this build"
                    LyricsSourceStatus.DISABLED -> "Switched off"
                    null -> "…"
                }
                PickerRow(
                    label = LyricsSourceIds.label(sourceId),
                    detail = detail,
                    selected = currentSourceId == sourceId,
                    enabled = status == LyricsSourceStatus.FOUND,
                    onClick = { onPick(sourceId) }
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    }
}

@Composable
private fun PickerRow(
    label: String,
    detail: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Text("Current", color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Wrong-song re-match (spec §7.2): search by a typed title, pick the
 *  right record, and it becomes this song's lyrics. */
@Composable
internal fun LyricsRematchDialog(
    initialQuery: String,
    service: LyricsService,
    onPick: (LyricsDocument) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    var hits by remember { mutableStateOf<List<LyricsSearchHit>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .background2()
                .padding(20.dp)
        ) {
            Text("Wrong song? Search by title", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Title or artist - title") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        searching = true
                        message = ""
                        scope.launch {
                            val found = withContext(Dispatchers.IO) {
                                runCatching { service.search(query) }.getOrDefault(emptyList())
                            }
                            hits = found
                            searching = false
                            if (found.isEmpty()) message = "Nothing found for that search."
                        }
                    },
                    enabled = query.isNotBlank() && !searching
                ) { Text(if (searching) "Searching…" else "Search") }
            }
            if (message.isNotBlank()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                items(hits) { hit ->
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    val document = withContext(Dispatchers.IO) {
                                        runCatching { service.fetchHit(hit) }.getOrNull()
                                    }
                                    if (document != null) onPick(document) else {
                                        message = "That result has no lyrics to use."
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = hit.title,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = listOf(
                                hit.artist,
                                hit.album,
                                LyricsSourceIds.label(hit.sourceId),
                                if (hit.durationMs > 0) Formatters.duration(hit.durationMs) else ""
                            ).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    }
}

/**
 * The built-in lyric editor (spec §7.2): start from another source's
 * lyrics, paste LRC/TTML (timings kept), open an LRC/TTML file, stamp
 * lines and words against the playing song (slow it down first if you
 * like), assign singers, mark instrumental, and save — as word-by-word
 * LRC, kept as this song's own lyrics. Export writes an .lrc file.
 */
@Composable
internal fun LyricsEditorDialog(
    initialDocument: LyricsDocument?,
    service: AudioPlaybackService,
    onSave: (LyricsDocument) -> Unit,
    onDismiss: () -> Unit
) {
    val engineState by service.engineState.collectAsState()
    var lines by remember {
        mutableStateOf(initialDocument?.lines?.toMutableList() ?: mutableListOf())
    }
    var selected by remember { mutableIntStateOf(0) }
    var wordCursor by remember { mutableIntStateOf(0) }
    var pasteText by remember { mutableStateOf("") }
    var instrumental by remember { mutableStateOf(initialDocument?.instrumental ?: false) }
    val scope = rememberCoroutineScope()

    fun replaceLines(newLines: List<LyricLine>) {
        lines = newLines.toMutableList()
        selected = 0
        wordCursor = 0
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .background2()
                .padding(20.dp)
        ) {
            Text("Lyric editor", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.5f, 0.75f, 1.0f).forEach { rate ->
                    FilterChip(
                        selected = engineState.rate == rate,
                        onClick = { service.setRate(rate) },
                        label = { Text("${rate}x") }
                    )
                }
                Button(onClick = { service.togglePlay() }) {
                    Text(if (engineState.playing) "Pause" else "Play")
                }
            }
            OutlinedTextField(
                value = pasteText,
                onValueChange = { pasteText = it },
                label = { Text("Paste LRC or TTML") },
                modifier = Modifier.fillMaxWidth().heightIn(max = 90.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = {
                    if (pasteText.isNotBlank()) {
                        replaceLines(LyricsParser.parse(pasteText, LyricsSourceIds.LOCAL).lines)
                    }
                }) { Text("Load pasted") }
                OutlinedButton(onClick = {
                    scope.launch {
                        val file = pickFile(open = true) ?: return@launch
                        val text = withContext(Dispatchers.IO) {
                            runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                        } ?: return@launch
                        replaceLines(LyricsParser.parse(text, LyricsSourceIds.LOCAL).lines)
                    }
                }) { Text("Open file") }
                OutlinedButton(onClick = {
                    scope.launch {
                        val file = pickFile(open = false) ?: return@launch
                        val document = buildDocument(lines, instrumental, initialDocument)
                        withContext(Dispatchers.IO) {
                            runCatching {
                                file.writeText(LyricsParser.toLrc(document), Charsets.UTF_8)
                            }
                        }
                    }
                }) { Text("Export .lrc") }
            }
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                itemsIndexed(lines) { index, line ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable {
                                selected = index
                                wordCursor = 0
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (line.startMs >= 0) LyricsParser.formatStamp(line.startMs) else "--:--",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (index == selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(64.dp)
                        )
                        if (index == selected) {
                            OutlinedTextField(
                                value = line.text,
                                onValueChange = { newText ->
                                    lines = lines.toMutableList().also {
                                        it[index] = line.copy(
                                            text = newText,
                                            words = emptyList()
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = {
                    val line = lines.getOrNull(selected) ?: return@Button
                    lines = lines.toMutableList().also {
                        it[selected] = line.copy(startMs = engineState.positionMs)
                    }
                }) { Text("Stamp line") }
                Button(onClick = {
                    val line = lines.getOrNull(selected) ?: return@Button
                    val words = if (line.words.isNotEmpty()) {
                        line.words.toMutableList()
                    } else {
                        line.text.split(Regex("\\s+")).filter { it.isNotBlank() }
                            .map { LyricWord(text = it, startMs = -1, endMs = -1) }
                            .toMutableList()
                    }
                    if (wordCursor in words.indices) {
                        words[wordCursor] = words[wordCursor].copy(
                            startMs = engineState.positionMs,
                            endMs = -1
                        )
                        wordCursor++
                        lines = lines.toMutableList().also {
                            it[selected] = line.copy(words = words)
                        }
                    }
                }) { Text("Stamp word") }
                OutlinedButton(onClick = {
                    val line = lines.getOrNull(selected) ?: return@OutlinedButton
                    val nextSinger = when (line.singer) {
                        null -> "v1"
                        "v1" -> "v2"
                        "v2" -> "bg"
                        else -> null
                    }
                    lines = lines.toMutableList().also {
                        it[selected] = line.copy(singer = nextSinger)
                    }
                }) { Text("Singer: ${lines.getOrNull(selected)?.singer ?: "—"}") }
                OutlinedButton(onClick = {
                    lines = (lines + LyricLine(startMs = engineState.positionMs, text = ""))
                        .sortedBy { it.startMs }.toMutableList()
                }) { Text("Add line") }
                OutlinedButton(onClick = {
                    if (selected in lines.indices) {
                        lines = lines.toMutableList().also { it.removeAt(selected) }
                        selected = selected.coerceAtMost((lines.size - 1).coerceAtLeast(0))
                    }
                }) { Text("Delete line") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = instrumental, onCheckedChange = { instrumental = it })
                Text("Mark as instrumental")
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(onClick = {
                    onSave(buildDocument(lines, instrumental, initialDocument))
                }) { Text("Save lyrics") }
            }
        }
    }
}

private fun buildDocument(
    lines: List<LyricLine>,
    instrumental: Boolean,
    base: LyricsDocument?
): LyricsDocument {
    val sorted = lines.sortedBy { it.startMs }
    val kind = when {
        instrumental -> LyricsKind.PLAIN
        sorted.any { it.words.any { word -> word.startMs >= 0 } } -> LyricsKind.WORD
        sorted.any { it.startMs >= 0 } -> LyricsKind.LINE
        else -> LyricsKind.PLAIN
    }
    return LyricsDocument(
        sourceId = LyricsSourceIds.LOCAL,
        kind = kind,
        lines = sorted,
        instrumental = instrumental,
        title = base?.title.orEmpty(),
        artist = base?.artist.orEmpty(),
        album = base?.album.orEmpty()
    )
}

private suspend fun pickFile(open: Boolean): File? = withContext(Dispatchers.IO) {
    var chosen: File? = null
    SwingUtilities.invokeAndWait {
        val chooser = JFileChooser()
        val result = if (open) chooser.showOpenDialog(null) else chooser.showSaveDialog(null)
        if (result == JFileChooser.APPROVE_OPTION) chosen = chooser.selectedFile
    }
    chosen
}

/** Dialog surface colour without repeating the shape boilerplate. */
@Composable
private fun Modifier.background2(): Modifier = this.background(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp)
)
