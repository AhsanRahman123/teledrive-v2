package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.AccentLevel
import com.drdisagree.teledrive.domain.model.AlbumSortField
import com.drdisagree.teledrive.domain.model.FileIconColorsCodec
import com.drdisagree.teledrive.domain.model.FileIconKind
import com.drdisagree.teledrive.domain.model.PlayerBackingStrength
import com.drdisagree.teledrive.domain.model.PlayerCustomColorsCodec
import com.drdisagree.teledrive.domain.model.PlayerIconColor
import com.drdisagree.teledrive.domain.model.PlayerTheme
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.ThumbnailSize
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.model.playerChromeTokens
import com.drdisagree.teledrive.presentation.components.ApkIconColor
import com.drdisagree.teledrive.presentation.components.FolderIconColor
import com.drdisagree.teledrive.presentation.components.ProgramIconColor
import com.drdisagree.teledrive.presentation.components.ThumbnailPill
import com.drdisagree.teledrive.presentation.components.ThumbnailPillSpec
import com.drdisagree.teledrive.presentation.components.iconFor
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.presentation.components.iconColor

// One dot per distinct hue — near-duplicate teals/purples read as
// the same colour twice (2.1.6 verdict).
private val SWATCHES = listOf(
    0xFF4F86F7L, 0xFF9B5DE5L, 0xFF00A896L, 0xFFD97706L,
    0xFF3FA34DL, 0xFFF4A62AL, 0xFFE5484DL, 0xFF8A93A6L
)

@Composable
private fun <T> ChipRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    subtitle: String? = null
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { Text(label) }
                )
            }
        }
    }
}

private fun defaultIconColor(kind: FileIconKind): Color = when (kind) {
    FileIconKind.PHOTO -> FileCategory.IMAGE.iconColor()
    FileIconKind.VIDEO -> FileCategory.VIDEO.iconColor()
    FileIconKind.AUDIO -> FileCategory.AUDIO.iconColor()
    FileIconKind.PDF -> com.drdisagree.teledrive.presentation
        .components.colorForFamily(
            com.drdisagree.teledrive.core.files.FileIconFamily.PDF
        )
    FileIconKind.DOCUMENT -> FileCategory.DOCUMENT.iconColor()
    FileIconKind.ARCHIVE -> FileCategory.ARCHIVE.iconColor()
    FileIconKind.APK -> ApkIconColor
    FileIconKind.PROGRAM -> ProgramIconColor
    FileIconKind.OTHER -> FileCategory.OTHER.iconColor()
    FileIconKind.FOLDER -> FolderIconColor
}

private fun iconForKind(kind: FileIconKind) = when (kind) {
    FileIconKind.PHOTO -> iconFor(FileCategory.IMAGE)
    FileIconKind.VIDEO -> iconFor(FileCategory.VIDEO)
    FileIconKind.AUDIO -> iconFor(FileCategory.AUDIO)
    FileIconKind.PDF -> com.drdisagree.teledrive.presentation
        .components.iconForFamily(
            com.drdisagree.teledrive.core.files.FileIconFamily.PDF
        )
    FileIconKind.DOCUMENT -> iconFor(FileCategory.DOCUMENT)
    FileIconKind.ARCHIVE -> iconFor(FileCategory.ARCHIVE)
    FileIconKind.APK -> com.drdisagree.teledrive.presentation
        .components.iconForFamily(
            com.drdisagree.teledrive.core.files.FileIconFamily.APK
        )
    FileIconKind.PROGRAM -> com.drdisagree.teledrive.presentation
        .components.iconForFamily(
            com.drdisagree.teledrive.core.files.FileIconFamily.PROGRAM
        )
    FileIconKind.OTHER -> iconFor(FileCategory.OTHER)
    FileIconKind.FOLDER -> Icons.Filled.Folder
}

/**
 * 2.1.6 slice 4 Appearance parity: thumbnail pills toggle, accent
 * level, per-file-type icon colours (his example), album sort and
 * archive thumbnail size.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceParitySection(
    prefs: UserPreferences,
    update: ((UserPreferences) -> UserPreferences) -> Unit
) {
    SettingsSectionTitle("Thumbnails and icons")
    SettingsGroup {
        add {
            SettingsSwitchRow(
                title = "Thumbnail number pills",
                subtitle = "Number and kind on every thumbnail, renumbered live. " +
                    "Offline files say Offline.",
                checked = prefs.showThumbnailPills,
                onChange = { value -> update { it.copy(showThumbnailPills = value) } }
            )
        }
        add {
            ChipRow(
                title = "Accent level",
                options = listOf(
                    AccentLevel.LIGHT to "Light",
                    AccentLevel.MEDIUM to "Medium",
                    AccentLevel.DEEP to "Deep"
                ),
                selected = prefs.accentLevel,
                onSelect = { level -> update { it.copy(accentLevel = level) } }
            )
        }
        add {
            ChipRow(
                title = "Album sort",
                subtitle = "How albums in Gallery are ordered",
                options = listOf(
                    AlbumSortField.NAME to "Name",
                    AlbumSortField.DATE_MODIFIED to "Date",
                    AlbumSortField.ITEM_COUNT to "Item count"
                ),
                selected = prefs.albumSortField,
                onSelect = { field -> update { it.copy(albumSortField = field) } }
            )
        }
        add {
            ChipRow(
                title = "Album sort direction",
                options = listOf(
                    SortDirection.ASCENDING to "Ascending",
                    SortDirection.DESCENDING to "Descending"
                ),
                selected = prefs.albumSortDirection,
                onSelect = { dir -> update { it.copy(albumSortDirection = dir) } }
            )
        }
        add {
            ChipRow(
                title = "Archive thumbnail size",
                subtitle = "Picture size inside zip and 7z files",
                options = listOf(
                    ThumbnailSize.SMALL to "Small",
                    ThumbnailSize.MEDIUM to "Medium",
                    ThumbnailSize.BIG to "Big"
                ),
                selected = prefs.archiveThumbnailSize,
                onSelect = { size -> update { it.copy(archiveThumbnailSize = size) } }
            )
        }
    }

    SettingsSectionTitle("File icons")
    val custom = FileIconColorsCodec.parse(prefs.fileIconColors)
    // One kind at a time: ten kinds each with a full swatch row
    // made Appearance a huge scroll. Pick a kind above (ring =
    // chosen), its colours are the one row below.
    var selectedKind by remember { mutableStateOf(FileIconKind.PHOTO) }
    SettingsGroup {
        add {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FileIconKind.entries.forEach { kind ->
                    val kindColor = custom[kind]?.let { Color(it) }
                        ?: defaultIconColor(kind)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (kind == selectedKind) {
                                    Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(12.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { selectedKind = kind }
                            .padding(6.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(kindColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForKind(kind),
                                contentDescription = kind.label,
                                tint = kindColor,
                                modifier = Modifier.size(28.dp)
                            )
                            if (prefs.showThumbnailPills) {
                                ThumbnailPill(
                                    spec = ThumbnailPillSpec(
                                        text = "1 " + kind.label,
                                        fontSizeSp = 8.5f,
                                        horizontalPaddingDp = 5f,
                                        verticalPaddingDp = 1.5f,
                                        insetDp = 4f
                                    ),
                                    modifier = Modifier.align(Alignment.BottomStart)
                                        .padding(3.dp)
                                )
                            }
                        }
                        Text(kind.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        add {
            val kind = selectedKind
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = iconForKind(kind),
                        contentDescription = null,
                        tint = custom[kind]?.let { Color(it) }
                            ?: defaultIconColor(kind),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        kind.label + " colour",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    if (kind in custom) {
                        TextButton(onClick = {
                            update {
                                it.copy(
                                    fileIconColors = FileIconColorsCodec.withValue(
                                        it.fileIconColors, kind, null
                                    )
                                )
                            }
                        }) { Text("Reset") }
                    }
                }
                FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Built-in colour first, ringed while it is
                    // the one in use — selection is always shown.
                    Box(
                        modifier = Modifier.size(30.dp)
                            .clip(CircleShape)
                            .background(defaultIconColor(kind))
                            .then(
                                if (kind !in custom) {
                                    Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape
                                    )
                                } else {
                                    Modifier.border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        CircleShape
                                    )
                                }
                            )
                            .clickable {
                                update {
                                    it.copy(
                                        fileIconColors =
                                            FileIconColorsCodec.withValue(
                                                it.fileIconColors, kind, null
                                            )
                                    )
                                }
                            }
                    )
                    SWATCHES.forEach { argb ->
                        Box(
                            modifier = Modifier.size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .then(
                                    if (custom[kind] == argb) {
                                        Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            CircleShape
                                        )
                                    }
                                )
                                .clickable {
                                    update {
                                        it.copy(
                                            fileIconColors =
                                                FileIconColorsCodec.withValue(
                                                    it.fileIconColors, kind, argb
                                                )
                                        )
                                    }
                                }
                        )
                    }
                }
                Text(
                    "The first dot is the built-in colour.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        add {
            SettingsClickRow(
                title = "Reset all file icon colours",
                subtitle = "Back to the built-in palette everywhere",
                onClick = { update { it.copy(fileIconColors = "") } }
            )
        }
    }
}

/**
 * Item 8 player customisation core + item 4 contrast guard preview +
 * lyrics Settings surface. Per-button colours ride the same codec;
 * the guard substitutes a readable glyph when a pick would vanish.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackParitySection(
    prefs: UserPreferences,
    update: ((UserPreferences) -> UserPreferences) -> Unit
) {
    SettingsSectionTitle("Player look")
    SettingsGroup {
        add {
            ChipRow(
                title = "Player theme",
                options = listOf(
                    PlayerTheme.AUTO to "Auto (follow app)",
                    PlayerTheme.DARK to "Dark",
                    PlayerTheme.LIGHT to "Light",
                    PlayerTheme.TRANSPARENT to "Transparent"
                ),
                selected = prefs.playerTheme,
                onSelect = { theme -> update { it.copy(playerTheme = theme) } }
            )
        }
        add {
            ChipRow(
                title = "Player icon colour",
                options = listOf(
                    PlayerIconColor.THEME_DEFAULT to "Theme",
                    PlayerIconColor.BLACK to "Black",
                    PlayerIconColor.WHITE to "White"
                ),
                // No chip reads selected while a custom colour is
                // the one actually applied (2.1.7).
                selected = prefs.playerIconColor.takeIf {
                    PlayerCustomColorsCodec.parse(
                        prefs.playerCustomColors
                    )["dark.icon"] == null
                },
                // Picking Theme/Black/White must take effect at once:
                // a stale custom colour used to silently override the
                // chip, so White appeared to change the red preview
                // instead (2.1.6 cross-wired verdict).
                onSelect = { color ->
                    update {
                        it.copy(
                            playerIconColor = color,
                            playerCustomColors = PlayerCustomColorsCodec.withValue(
                                it.playerCustomColors, "dark.icon", null
                            )
                        )
                    }
                }
            )
        }
        add {
            ChipRow(
                title = "Control backing",
                options = listOf(
                    PlayerBackingStrength.SOFT to "Soft",
                    PlayerBackingStrength.STRONG to "Strong"
                ),
                selected = prefs.playerBackingStrength,
                onSelect = { strength -> update { it.copy(playerBackingStrength = strength) } }
            )
        }
        add {
            // Preview = the player's exact tokens (playerChromeTokens,
            // shared with RestoredVideoPlayer): theme, icon colour,
            // custom colour and backing resolve identically here and
            // in the player, on a bright scene and a dark scene.
            val appDark = MaterialTheme.colorScheme.background.let {
                (0.299f * it.red + 0.587f * it.green + 0.114f * it.blue) < 0.5f
            }
            val tokens = playerChromeTokens(
                theme = prefs.playerTheme,
                iconColor = prefs.playerIconColor,
                customIconArgb = PlayerCustomColorsCodec.parse(
                    prefs.playerCustomColors
                )["dark.icon"],
                backing = prefs.playerBackingStrength,
                appDark = appDark
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Preview on bright and dark scenes", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                // The real tray, miniaturised (2.1.7): seek row,
                // transport row and labelled sliders in the exact
                // player tokens — not a pill that resembles nothing.
                val tint = Color(tokens.tintArgb)
                val text = Color(tokens.textArgb)
                val accent = Color(tokens.accentArgb)
                val accentEdge = Color(tokens.accentEdgeArgb)
                val halo = Color(tokens.haloArgb)
                    .copy(alpha = tokens.haloAlpha)
                val backing = Color(tokens.backingArgb)
                    .copy(alpha = tokens.backingAlpha)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(Color.White to "Bright scene", Color.Black to "Dark scene")
                        .forEach { (scene, label) ->
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(scene)
                                        .border(
                                            1.dp, MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .padding(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            // Single layer (F3):
                                            // backing alpha is the
                                            // effective alpha.
                                            .background(backing)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text("0:42", color = text, style = MaterialTheme.typography.labelSmall)
                                            Box(
                                                modifier = Modifier.weight(1f).height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(text.copy(alpha = 0.35f))
                                            ) {
                                                Box(
                                                    modifier = Modifier.fillMaxWidth(0.35f)
                                                        .height(4.dp)
                                                        .background(
                                                            accent,
                                                            RoundedCornerShape(2.dp)
                                                        )
                                                        .border(
                                                            1.dp, accentEdge,
                                                            RoundedCornerShape(2.dp)
                                                        ),
                                                    contentAlignment =
                                                        Alignment.CenterEnd
                                                ) {
                                                    // Thumb with edge
                                                    // at the fill end,
                                                    // same-pole safe.
                                                    Box(
                                                        modifier = Modifier
                                                            .offset(x = 6.dp)
                                                            .size(12.dp)
                                                            .background(
                                                                accent,
                                                                CircleShape
                                                            )
                                                            .border(
                                                                2.dp,
                                                                accentEdge,
                                                                CircleShape
                                                            )
                                                    )
                                                }
                                            }
                                            Text("-1:58", color = text, style = MaterialTheme.typography.labelSmall)
                                        }
                                        // FlowRow: at narrow settings width
                                        // this tray row clipped (bug hunt).
                                        FlowRow(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            // Glyphs with halo (F3):
                                            // exact tint on top,
                                            // contrasting copies
                                            // behind, as in player.
                                            Box {
                                                for ((dx, dy) in listOf(
                                                    -1 to 0, 1 to 0,
                                                    0 to -1, 0 to 1
                                                )) {
                                                    Text(
                                                        "⏮  ▶  ⏭",
                                                        color = halo,
                                                        modifier = Modifier
                                                            .offset(
                                                                x = dx.dp,
                                                                y = dy.dp
                                                            )
                                                    )
                                                }
                                                Text("⏮  ▶  ⏭", color = tint)
                                            }
                                            Text("Volume 80%", color = text, style = MaterialTheme.typography.labelSmall)
                                            Text("Brightness 100%", color = text, style = MaterialTheme.typography.labelSmall)
                                            Text("1.5x  ⟳", color = text, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Text(
                                    label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                }
                Text(
                    "Theme sets the panel, backing sets how solid " +
                        "it is, and the icon colour is exact — " +
                        "exactly as shown here and in the player.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        add {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Player icon colour (custom)", style = MaterialTheme.typography.bodyLarge)
                FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val selectedCustom = PlayerCustomColorsCodec.parse(
                        prefs.playerCustomColors
                    )["dark.icon"]
                    SWATCHES.forEach { argb ->
                        Box(
                            modifier = Modifier.size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .then(
                                    if (selectedCustom == argb) {
                                        Modifier.border(
                                            3.dp,
                                            MaterialTheme.colorScheme.primary,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outline,
                                            CircleShape
                                        )
                                    }
                                )
                                .clickable {
                                    update {
                                        it.copy(
                                            playerCustomColors =
                                                PlayerCustomColorsCodec.withValue(
                                                    it.playerCustomColors, "dark.icon", argb
                                                )
                                        )
                                    }
                                }
                        )
                    }
                    TextButton(onClick = {
                        update {
                            it.copy(
                                playerCustomColors = PlayerCustomColorsCodec.withValue(
                                    it.playerCustomColors, "dark.icon", null
                                )
                            )
                        }
                    }) { Text("Reset") }
                }
            }
        }
    }

    SettingsSectionTitle("Lyrics")
    SettingsGroup {
        add {
            SettingsSwitchRow(
                title = "Show lyrics",
                subtitle = "Synced lyrics on the audio player",
                checked = prefs.showLyrics,
                onChange = { value -> update { it.copy(showLyrics = value) } }
            )
        }
        add {
            SettingsSliderRow(
                title = "Lyrics sync offset (ms)",
                value = prefs.lyricsSyncOffsetMs.toInt().coerceIn(-5000, 5000),
                range = -5000..5000,
                onChange = { value ->
                    update { it.copy(lyricsSyncOffsetMs = (value / 100 * 100).toLong()) }
                },
                valueLabel = { it.toString() + " ms" }
            )
        }
        add {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Romanization", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Latin reading under Chinese, Japanese and Korean lines",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("zh" to "Chinese", "ja" to "Japanese", "ko" to "Korean")
                        .forEach { (code, label) ->
                            FilterChip(
                                selected = code in prefs.lyricsRomanizationLanguages,
                                onClick = {
                                    update {
                                        val next = if (code in it.lyricsRomanizationLanguages) {
                                            it.lyricsRomanizationLanguages - code
                                        } else {
                                            it.lyricsRomanizationLanguages + code
                                        }
                                        it.copy(lyricsRomanizationLanguages = next)
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                }
            }
        }
    }
}

/** Item 22: per-channel counts+sizes by kind, trash split, from the index. */
@Composable
fun StorageByKindSection(viewModel: SettingsViewModel) {
    val usage by viewModel.storageByKind.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Text(
            "From the local index. A drive that was never indexed on this " +
                "PC can only show the files the index knows.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        if (usage.isEmpty()) {
            Text(
                "No indexed files yet.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp)
            )
        }
        usage.forEach { channel ->
            val drive = channel.channel
            SettingsSectionTitle(
                when {
                    channel.isLocalOnly -> "Local only (no drive)"
                    drive != null -> drive.title +
                        if (drive.isActive) " (active)" else ""
                    else -> "Drive " + channel.chatId
                }
            )
            SettingsGroup {
                add {
                    SettingsInfoRow(
                        title = channel.totalFiles.toString() + " files · " +
                            com.drdisagree.teledrive.presentation.common.Formatters
                                .bytes(channel.totalBytes)
                    )
                }
                channel.kinds.filter { it.fileCount > 0 }.forEach { kind ->
                    add {
                        SettingsInfoRow(
                            title = kind.category.name.lowercase()
                                .replaceFirstChar { it.uppercase() } +
                                " · " + kind.fileCount + " files",
                            trailing = {
                                Text(
                                    com.drdisagree.teledrive.presentation.common.Formatters
                                        .bytes(kind.totalBytes) + " (" +
                                        (kind.shareOf(channel.totalBytes) * 100).toInt() + "%)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                }
                if (channel.trashedFiles > 0) {
                    add {
                        SettingsInfoRow(
                            title = "Trash · " + channel.trashedFiles + " files",
                            trailing = {
                                Text(
                                    com.drdisagree.teledrive.presentation.common.Formatters
                                        .bytes(channel.trashedBytes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                }
                if (channel.indexMayBeIncomplete) {
                    add {
                        Text(
                            "This drive is not fully indexed here yet, so these " +
                                "numbers may be lower than the real total.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
