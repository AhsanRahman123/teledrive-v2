package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.ui.DesktopPickerRouter
import com.drdisagree.teledrive.desktop.ui.LocalDesktopPickerRouter
import com.drdisagree.teledrive.desktop.ui.PickerKind
import com.drdisagree.teledrive.desktop.ui.PickerRequest
import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.player_add_line
import com.drdisagree.teledrive.desktop.resources.player_cancel
import com.drdisagree.teledrive.desktop.resources.player_close
import com.drdisagree.teledrive.desktop.resources.player_current
import com.drdisagree.teledrive.desktop.resources.player_delete_line
import com.drdisagree.teledrive.desktop.resources.player_export_lrc
import com.drdisagree.teledrive.desktop.resources.player_kind_not_found
import com.drdisagree.teledrive.desktop.resources.player_load_pasted
import com.drdisagree.teledrive.desktop.resources.player_lyric_editor
import com.drdisagree.teledrive.desktop.resources.player_lyrics_searching
import com.drdisagree.teledrive.desktop.resources.player_lyrics_source_title
import com.drdisagree.teledrive.desktop.resources.player_mark_instrumental
import com.drdisagree.teledrive.desktop.resources.player_open_file
import com.drdisagree.teledrive.desktop.resources.player_paste_lrc
import com.drdisagree.teledrive.desktop.resources.player_pause
import com.drdisagree.teledrive.desktop.resources.player_play
import com.drdisagree.teledrive.desktop.resources.player_rate_value
import com.drdisagree.teledrive.desktop.resources.player_rematch_none
import com.drdisagree.teledrive.desktop.resources.player_rematch_unusable
import com.drdisagree.teledrive.desktop.resources.player_save_lyrics
import com.drdisagree.teledrive.desktop.resources.player_search
import com.drdisagree.teledrive.desktop.resources.player_search_hint_lyrics
import com.drdisagree.teledrive.desktop.resources.player_singer
import com.drdisagree.teledrive.desktop.resources.player_source_automatic
import com.drdisagree.teledrive.desktop.resources.player_source_automatic_detail
import com.drdisagree.teledrive.desktop.resources.player_source_disabled
import com.drdisagree.teledrive.desktop.resources.player_source_not_in_build
import com.drdisagree.teledrive.desktop.resources.player_source_rejected
import com.drdisagree.teledrive.desktop.resources.player_stamp_line
import com.drdisagree.teledrive.desktop.resources.player_stamp_word
import com.drdisagree.teledrive.desktop.resources.player_wrong_song
import org.jetbrains.compose.resources.stringResource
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
    onDismiss: () -> Unit,
    showingSourceId: String? = null,
    trackDurationMs: Long = 0L,
    nudgeMs: Long = 0L,
    onNudge: (Long) -> Unit = {},
    onWrongSong: () -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .background2()
                .padding(20.dp)
        ) {
            Text(stringResource(Res.string.player_lyrics_source_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            PickerRow(
                label = stringResource(Res.string.player_source_automatic),
                detail = if (showingSourceId != null) {
                    "Showing " + lyricsSourceText(showingSourceId)
                } else {
                    stringResource(Res.string.player_source_automatic_detail)
                },
                badge = null,
                selected = currentSourceId == null,
                enabled = true,
                onClick = { onPick(null) }
            )
            if (resolution?.perSource?.containsKey(LyricsSourceIds.LOCAL) == true) {
                val localDoc = resolution.perSource[LyricsSourceIds.LOCAL]
                PickerRow(
                    label = lyricsSourceText(LyricsSourceIds.LOCAL),
                    detail = matchedDetail(localDoc, trackDurationMs),
                    badge = lyricsKindText(LyricsSelector.kindKey(localDoc)),
                    selected = currentSourceId == LyricsSourceIds.LOCAL,
                    enabled = true,
                    onClick = { onPick(LyricsSourceIds.LOCAL) }
                )
            }
            LyricsSourceIds.DEFAULT_ORDER.forEach { sourceId ->
                val document = resolution?.perSource?.get(sourceId)
                val status = resolution?.statuses?.get(sourceId)
                val badge = when (status) {
                    LyricsSourceStatus.FOUND ->
                        lyricsKindText(LyricsSelector.kindKey(document))
                    LyricsSourceStatus.NOT_FOUND ->
                        stringResource(Res.string.player_kind_not_found)
                    LyricsSourceStatus.UNAVAILABLE ->
                        stringResource(Res.string.player_source_not_in_build)
                    LyricsSourceStatus.DISABLED ->
                        stringResource(Res.string.player_source_disabled)
                    LyricsSourceStatus.REJECTED ->
                        stringResource(Res.string.player_source_rejected)
                    null -> "…"
                }
                PickerRow(
                    label = lyricsSourceText(sourceId),
                    detail = matchedDetail(document, trackDurationMs),
                    badge = badge,
                    selected = currentSourceId == sourceId,
                    enabled = status == LyricsSourceStatus.FOUND,
                    onClick = { onPick(sourceId) }
                )
            }
            Spacer(Modifier.height(8.dp))
            // Timing offset + wrong-song search live in the picker
            // too (Limusic, 2.1.19); playback never stops here.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Timing offset",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onNudge(-250) }) { Text("Earlier") }
                Text("%+.2f s".format(lyricsOffsetDisplayMs(nudgeMs) / 1000.0))
                TextButton(onClick = { onNudge(250) }) { Text("Later") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onWrongSong) {
                    Text(stringResource(Res.string.player_wrong_song))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.player_close))
                }
            }
        }
    }
}

/** Matched recording + length gap, so a wrong cut is visible
 *  before picking it; a synced gap over 5 s warns of drift. */
@Composable
private fun matchedDetail(
    document: LyricsDocument?,
    trackDurationMs: Long
): String {
    if (document == null) return ""
    val parts = mutableListOf<String>()
    val who = listOf(document.title, document.artist)
        .filter { it.isNotBlank() }.joinToString(" — ")
    if (who.isNotBlank()) parts += who
    if (document.declaredLengthMs > 0) {
        parts += Formatters.duration(document.declaredLengthMs)
        lyricsLengthGapText(
            trackDurationMs, document.declaredLengthMs, document.isSynced
        )?.let { parts += it }
    } else if (document.isSynced) {
        parts += "length unknown"
    }
    return parts.joinToString(" · ")
}

@Composable
private fun PickerRow(
    label: String,
    detail: String,
    badge: String?,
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
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
        if (badge != null) {
            Text(
                text = badge.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer,
                        RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        if (selected) {
            Text(stringResource(Res.string.player_current), color = MaterialTheme.colorScheme.primary)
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
    var message by remember { mutableStateOf<RematchMessage?>(null) }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .background2()
                .padding(20.dp)
        ) {
            Text(stringResource(Res.string.player_wrong_song), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.drdisagree.teledrive.presentation.components
                    .AppSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(
                        Res.string.player_search_hint_lyrics
                    ),
                    label = stringResource(Res.string.player_search_hint_lyrics),
                    modifier = Modifier.weight(1f).reportTextInputFocus()
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        searching = true
                        message = null
                        scope.launch {
                            val found = withContext(Dispatchers.IO) {
                                runCatching { service.search(query) }.getOrDefault(emptyList())
                            }
                            hits = found
                            searching = false
                            if (found.isEmpty()) message = RematchMessage.NONE_FOUND
                        }
                    },
                    enabled = query.isNotBlank() && !searching
                ) {
                    Text(
                        if (searching) stringResource(Res.string.player_lyrics_searching)
                        else stringResource(Res.string.player_search)
                    )
                }
            }
            if (message != null) {
                Text(
                    text = stringResource(
                        when (message) {
                            RematchMessage.NONE_FOUND -> Res.string.player_rematch_none
                            RematchMessage.UNUSABLE -> Res.string.player_rematch_unusable
                            null -> Res.string.player_rematch_none
                        }
                    ),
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
                                        message = RematchMessage.UNUSABLE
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
                                lyricsSourceText(hit.sourceId),
                                if (hit.durationMs > 0) Formatters.duration(hit.durationMs) else ""
                            ).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.player_cancel)) }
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
    val pickerRouter = LocalDesktopPickerRouter.current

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
            Text(stringResource(Res.string.player_lyric_editor), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.5f, 0.75f, 1.0f).forEach { rate ->
                    FilterChip(
                        selected = engineState.rate == rate,
                        onClick = { service.setRate(rate) },
                        label = { Text(stringResource(Res.string.player_rate_value, rate)) }
                    )
                }
                Button(onClick = { service.togglePlay() }) {
                    Text(if (engineState.playing) stringResource(Res.string.player_pause) else stringResource(Res.string.player_play))
                }
            }
            OutlinedTextField(
                colors = lyricsFieldColors(),
                value = pasteText,
                onValueChange = { pasteText = it },
                label = { Text(stringResource(Res.string.player_paste_lrc)) },
                modifier = Modifier.fillMaxWidth().heightIn(max = 90.dp)
                    .reportTextInputFocus()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = {
                    if (pasteText.isNotBlank()) {
                        replaceLines(LyricsParser.parse(pasteText, LyricsSourceIds.LOCAL).lines)
                    }
                }) { Text(stringResource(Res.string.player_load_pasted)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        val file = pickFile(pickerRouter, open = true) ?: return@launch
                        val text = withContext(Dispatchers.IO) {
                            runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                        } ?: return@launch
                        replaceLines(LyricsParser.parse(text, LyricsSourceIds.LOCAL).lines)
                    }
                }) { Text(stringResource(Res.string.player_open_file)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        val file = pickFile(pickerRouter, open = false) ?: return@launch
                        val document = buildDocument(lines, instrumental, initialDocument)
                        withContext(Dispatchers.IO) {
                            runCatching {
                                file.writeText(LyricsParser.toLrc(document), Charsets.UTF_8)
                            }
                        }
                    }
                }) { Text(stringResource(Res.string.player_export_lrc)) }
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
                                colors = lyricsFieldColors(),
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
                                    .reportTextInputFocus()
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
                }) { Text(stringResource(Res.string.player_stamp_line)) }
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
                }) { Text(stringResource(Res.string.player_stamp_word)) }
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
                }) { Text(stringResource(Res.string.player_singer, lines.getOrNull(selected)?.singer ?: "—")) }
                OutlinedButton(onClick = {
                    lines = (lines + LyricLine(startMs = engineState.positionMs, text = ""))
                        .sortedBy { it.startMs }.toMutableList()
                }) { Text(stringResource(Res.string.player_add_line)) }
                OutlinedButton(onClick = {
                    if (selected in lines.indices) {
                        lines = lines.toMutableList().also { it.removeAt(selected) }
                        selected = selected.coerceAtMost((lines.size - 1).coerceAtLeast(0))
                    }
                }) { Text(stringResource(Res.string.player_delete_line)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = instrumental, onCheckedChange = { instrumental = it })
                Text(stringResource(Res.string.player_mark_instrumental))
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.player_cancel)) }
                Button(onClick = {
                    onSave(buildDocument(lines, instrumental, initialDocument))
                }) { Text(stringResource(Res.string.player_save_lyrics)) }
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

/**
 * Lyrics file picking goes through the chosen picker
 * (Ours/Windows/RustyFiles/Arke) like everywhere else;
 * export is save-name picking, which the router sends to
 * the Windows save dialog with a notice when the chosen
 * picker cannot name a new file. No router (outside the
 * platform providers) falls back to the AWT dialog.
 */
private suspend fun pickFile(
    router: DesktopPickerRouter?,
    open: Boolean
): File? {
    if (router != null) {
        val paths = router.pick(
            PickerRequest(
                kind = PickerKind.FILES,
                multiSelect = false,
                saveName = !open
            )
        )
        return paths.firstOrNull()?.let { File(it) }
    }
    return withContext(Dispatchers.IO) {
        var chosen: File? = null
        javax.swing.SwingUtilities.invokeAndWait {
            val dialog = java.awt.FileDialog(
                null as java.awt.Frame?,
                "",
                if (open) java.awt.FileDialog.LOAD
                else java.awt.FileDialog.SAVE
            )
            dialog.isVisible = true
            val name = dialog.file
            if (name != null) chosen = File(dialog.directory, name)
        }
        chosen
    }
}

/** Dialog surface colour without repeating the shape boilerplate. */
@Composable
private fun Modifier.background2(): Modifier = this.background(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp)
)

/** Rematch-dialog outcomes, rendered through resources at composition time. */
private enum class RematchMessage { NONE_FOUND, UNUSABLE }

/**
 * Picker length-gap text, truthful at the 5 s synced gate: a
 * 5.9 s gap warns and says 5.9 (integer seconds said "5s" with
 * no warning until 6.0). The shown number rounds UP to a tenth
 * so it never understates the gap. Null when there is no gap
 * to report.
 */
internal fun lyricsLengthGapText(
    trackDurationMs: Long,
    declaredLengthMs: Long,
    synced: Boolean
): String? {
    if (trackDurationMs <= 0 || declaredLengthMs <= 0) return null
    val gapMs = kotlin.math.abs(trackDurationMs - declaredLengthMs)
    if (gapMs == 0L) return null
    val tenths = (gapMs + 99) / 100
    val shown = if (tenths % 10L == 0L) {
        "${tenths / 10}s"
    } else {
        "${tenths / 10}.${tenths % 10}s"
    }
    return if (synced && gapMs > 5_000L) {
        "may drift ($shown length gap)"
    } else {
        "$shown length gap"
    }
}

/**
 * Explicit editor field colours (2.1.24 point 8): the dialog
 * surface is the app colour scheme's surface, so text, hint,
 * label and cursor come from that scheme — never inherited
 * from the player panel behind the dialog.
 */
@Composable
internal fun lyricsFieldColors(): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        cursorColor = MaterialTheme.colorScheme.primary,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme
            .onSurfaceVariant
    )
