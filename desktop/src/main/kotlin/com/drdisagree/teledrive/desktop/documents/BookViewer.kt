package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.ui.reportTextInputFocus
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.files.DocumentKind
import com.drdisagree.teledrive.desktop.documents.books.BookBlock
import com.drdisagree.teledrive.desktop.documents.books.BookHit
import com.drdisagree.teledrive.desktop.documents.books.BookTextIndex
import com.drdisagree.teledrive.desktop.documents.books.EpubParser
import com.drdisagree.teledrive.desktop.documents.books.Fb2Parser
import com.drdisagree.teledrive.desktop.documents.books.ParsedBook
import com.drdisagree.teledrive.desktop.resources.book_chapters
import com.drdisagree.teledrive.desktop.resources.book_find
import com.drdisagree.teledrive.desktop.resources.book_find_hint
import com.drdisagree.teledrive.desktop.resources.book_find_matches
import com.drdisagree.teledrive.desktop.resources.book_find_next
import com.drdisagree.teledrive.desktop.resources.book_find_none
import com.drdisagree.teledrive.desktop.resources.book_find_previous
import com.drdisagree.teledrive.desktop.resources.book_font_larger
import com.drdisagree.teledrive.desktop.resources.book_font_smaller
import com.drdisagree.teledrive.desktop.resources.book_open_failed
import com.drdisagree.teledrive.desktop.ui.OpenExternallyState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.presentation.components.LoadingState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

private data class FlatBlock(
    val chapterIndex: Int,
    val blockIndex: Int,
    val block: BookBlock,
    val isChapterStart: Boolean,
    val chapterTitle: String
)

/**
 * The reflowable book reader (EPUB / FB2, spec Part 8.2): one continuous
 * LazyColumn over every chapter, selectable text, a font scale, a chapters
 * panel, find with next/previous cycling over [BookTextIndex], and the
 * reading position + font scale remembered per file in [DocumentStateStore].
 * A book that cannot be parsed falls back to the open-externally state.
 */
@Composable
fun BookViewer(
    file: DriveFile,
    path: String,
    kind: DocumentKind,
    modifier: Modifier = Modifier
) {
    val stateStore = koinInject<DocumentStateStore>()
    val settingsRepository = org.koin.compose.getKoin()
        .getOrNull<com.drdisagree.teledrive.domain
            .repository.SettingsRepository>()
    val panelPrefs by (settingsRepository?.preferences
        ?: kotlinx.coroutines.flow.flowOf(null))
        .collectAsState(initial = null)
    var chaptersWidth by remember(
        panelPrefs?.viewerSidePanelWidthDp
    ) {
        mutableFloatStateOf(
            panelPrefs?.viewerSidePanelWidthDp ?: 260f
        )
    }
    val scope = rememberCoroutineScope()
    val initial = remember(file.id) { stateStore.bookStateFor(file.id) }

    var book by remember(file.id) { mutableStateOf<ParsedBook?>(null) }
    var loading by remember(file.id) { mutableStateOf(true) }
    var fontScale by remember(file.id) {
        mutableFloatStateOf(initial.fontScale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE))
    }
    var chaptersOpen by remember(file.id) { mutableStateOf(false) }
    var findOpen by remember(file.id) { mutableStateOf(false) }
    var findQuery by remember(file.id) { mutableStateOf("") }
    var hits by remember(file.id) { mutableStateOf<List<BookHit>>(emptyList()) }
    var currentHit by remember(file.id) { mutableIntStateOf(-1) }
    var highlightFlat by remember(file.id) { mutableIntStateOf(-1) }

    LaunchedEffect(file.id, path, kind) {
        loading = true
        book = withContext(Dispatchers.IO) {
            when (kind) {
                DocumentKind.EPUB -> EpubParser.parse(File(path))
                DocumentKind.FB2 -> Fb2Parser.parse(File(path))
                else -> null
            }
        }
        loading = false
    }

    val parsed = book
    if (loading) {
        Box(modifier = modifier.fillMaxSize()) { LoadingState() }
        return
    }
    if (parsed == null) {
        val snackbarHostState = remember { SnackbarHostState() }
        Box(modifier = modifier.fillMaxSize()) {
            OpenExternallyState(
                icon = Icons.Filled.MenuBook,
                file = file,
                path = path,
                snackbarHostState = snackbarHostState
            )
            Text(
                text = stringResource(DesktopRes.string.book_open_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.TopCenter).padding(16.dp)
            )
        }
        return
    }

    val flat = remember(parsed) {
        val out = mutableListOf<FlatBlock>()
        parsed.chapters.forEachIndexed { chapterIndex, chapter ->
            chapter.blocks.forEachIndexed { blockIndex, block ->
                out += FlatBlock(
                    chapterIndex = chapterIndex,
                    blockIndex = blockIndex,
                    block = block,
                    isChapterStart = blockIndex == 0,
                    chapterTitle = chapter.title
                )
            }
        }
        out
    }
    val flatIndexOf = remember(flat) {
        flat.mapIndexed { index, item -> (item.chapterIndex to item.blockIndex) to index }.toMap()
    }
    val chapterStartFlat = remember(flat) {
        flat.mapIndexedNotNull { index, item -> if (item.isChapterStart) index else null }
    }
    val textIndex = remember(parsed) { BookTextIndex(parsed.chapters) }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initial.firstVisibleItemIndex
            .coerceIn(0, (flat.size - 1).coerceAtLeast(0))
    )
    val currentChapter = flat.getOrNull(listState.firstVisibleItemIndex)?.chapterIndex ?: 0

    class BookSnapshotHolder {
        var snapshot: BookViewState = BookViewState()
    }
    val holder = remember(file.id) { BookSnapshotHolder() }
    SideEffect {
        holder.snapshot = BookViewState(
            firstVisibleItemIndex = listState.firstVisibleItemIndex,
            fontScale = fontScale
        )
    }
    LaunchedEffect(file.id) {
        snapshotFlow { listOf<Any?>(listState.firstVisibleItemIndex, fontScale) }
            .collectLatest {
                delay(600)
                stateStore.saveBook(file.id, holder.snapshot)
            }
    }
    DisposableEffect(file.id) {
        onDispose { stateStore.saveBook(file.id, holder.snapshot) }
    }

    fun jumpToHit(index: Int) {
        val hit = hits.getOrNull(index) ?: return
        currentHit = index
        val target = flatIndexOf[hit.chapterIndex to hit.blockIndex] ?: return
        highlightFlat = target
        scope.launch { listState.scrollToItem(target) }
    }

    fun cycleHit(delta: Int) {
        if (hits.isEmpty()) return
        val next = ((currentHit + delta) % hits.size + hits.size) % hits.size
        jumpToHit(next)
    }

    LaunchedEffect(highlightFlat) {
        if (highlightFlat >= 0) {
            delay(2500)
            highlightFlat = -1
        }
    }
    LaunchedEffect(findOpen, findQuery, parsed) {
        if (!findOpen) return@LaunchedEffect
        if (findQuery.isEmpty()) {
            hits = emptyList()
            currentHit = -1
            return@LaunchedEffect
        }
        delay(300)
        hits = textIndex.findAll(findQuery)
        if (hits.isNotEmpty()) jumpToHit(0) else currentHit = -1
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Column(modifier = Modifier.width(280.dp)) {
                Text(
                    text = parsed.title ?: file.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = parsed.chapters.getOrNull(currentChapter)?.title.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.book_font_smaller),
                onClick = {
                fontScale = (fontScale - 0.1f).coerceAtLeast(MIN_FONT_SCALE)
            }) {
                Icon(
                    Icons.Filled.Remove,
                    contentDescription = stringResource(DesktopRes.string.book_font_smaller)
                )
            }
            Text(
                text = "${(fontScale * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium
            )
            TooltipIconButton(
                tooltip = stringResource(DesktopRes.string.book_font_larger),
                onClick = {
                fontScale = (fontScale + 0.1f).coerceAtMost(MAX_FONT_SCALE)
            }) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(DesktopRes.string.book_font_larger)
                )
            }
            TextButton(onClick = { chaptersOpen = !chaptersOpen }) {
                Text(stringResource(DesktopRes.string.book_chapters))
            }
            // Labelled Find (2.1.19 standing rule).
            TextButton(onClick = { findOpen = !findOpen }) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(DesktopRes.string.book_find))
            }
        }

        if (findOpen) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                com.drdisagree.teledrive.presentation.components
                    .AppSearchField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    placeholder = stringResource(DesktopRes.string.book_find_hint),
                    modifier = Modifier.width(280.dp).reportTextInputFocus()
                )
                Text(
                    text = when {
                        hits.isNotEmpty() -> stringResource(
                            DesktopRes.string.book_find_matches, currentHit + 1, hits.size
                        )

                        findQuery.isNotEmpty() -> stringResource(DesktopRes.string.book_find_none)
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.book_find_previous),
                    onClick = { cycleHit(-1) }, enabled = hits.isNotEmpty()) {
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(DesktopRes.string.book_find_previous)
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.book_find_next),
                    onClick = { cycleHit(1) }, enabled = hits.isNotEmpty()) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(DesktopRes.string.book_find_next)
                    )
                }
                TooltipIconButton(
                    tooltip = stringResource(DesktopRes.string.book_find),
                    onClick = {
                    findOpen = false
                    hits = emptyList()
                    currentHit = -1
                }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(DesktopRes.string.book_find)
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (chaptersOpen) {
                LazyColumn(
                    modifier = Modifier.width(chaptersWidth.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    itemsIndexed(parsed.chapters) { chapterIndex, chapter ->
                        Text(
                            text = chapter.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (chapterIndex == currentChapter) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    chapterStartFlat.getOrNull(chapterIndex)?.let { target ->
                                        scope.launch { listState.scrollToItem(target) }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
                com.drdisagree.teledrive.presentation
                    .components.DraggableDivider(
                        currentWidthDp = chaptersWidth,
                        minWidthDp = 180f,
                        maxWidthDp = 480f,
                        defaultWidthDp = 260f,
                        onWidthChange = { chaptersWidth = it },
                        onWidthCommit = { width ->
                            scope.launch {
                                settingsRepository?.update {
                                    it.copy(
                                        viewerSidePanelWidthDp =
                                            width
                                    )
                                }
                            }
                        }
                    )
            }
            SelectionContainer {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(flat) { index, item ->
                        Column(
                            modifier = if (index == highlightFlat) {
                                Modifier.background(
                                    MaterialTheme.colorScheme.secondaryContainer
                                )
                            } else {
                                Modifier
                            }
                        ) {
                            if (item.isChapterStart) {
                                Text(
                                    text = item.chapterTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)
                                )
                            }
                            BookBlockView(block = item.block, fontScale = fontScale)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookBlockView(block: BookBlock, fontScale: Float) {
    val body = MaterialTheme.typography.bodyLarge
    when (block) {
        is BookBlock.Heading -> {
            val style = when (block.level) {
                1 -> MaterialTheme.typography.titleLarge
                2 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleSmall
            }
            Text(
                text = block.text,
                style = style.copy(fontSize = style.fontSize * fontScale),
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        is BookBlock.Paragraph -> Text(
            text = block.text,
            style = body.copy(
                fontSize = body.fontSize * fontScale,
                lineHeight = body.lineHeight * fontScale
            )
        )

        is BookBlock.ListItem -> Text(
            text = "•  ${block.text}",
            style = body.copy(
                fontSize = body.fontSize * fontScale,
                lineHeight = body.lineHeight * fontScale
            ),
            modifier = Modifier.padding(start = 12.dp)
        )

        is BookBlock.ImageRef -> Text(
            text = "[${block.source.substringAfterLast('/')}]",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private const val MIN_FONT_SCALE = 0.8f
private const val MAX_FONT_SCALE = 1.6f
