package com.drdisagree.teledrive.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.presentation.collection.CollectionType
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollbar
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import com.drdisagree.teledrive.presentation.components.DragPayload
import com.drdisagree.teledrive.presentation.components.ItemDragState
import com.drdisagree.teledrive.presentation.components.TooltipAnchor
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.itemDropTarget
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.collection_archived_title
import com.drdisagree.teledrive.resources.collection_favorites_title
import com.drdisagree.teledrive.resources.collection_hidden_title
import com.drdisagree.teledrive.resources.common_category_archives
import com.drdisagree.teledrive.resources.common_category_documents
import com.drdisagree.teledrive.resources.common_category_videos
import com.drdisagree.teledrive.resources.common_storage_channels
import com.drdisagree.teledrive.resources.nav_files
import com.drdisagree.teledrive.resources.nav_gallery
import com.drdisagree.teledrive.resources.nav_home
import com.drdisagree.teledrive.resources.nav_settings
import com.drdisagree.teledrive.resources.shell_categories
import com.drdisagree.teledrive.resources.shell_collapse_sidebar
import com.drdisagree.teledrive.resources.shell_collections
import com.drdisagree.teledrive.resources.shell_downloads
import com.drdisagree.teledrive.resources.shell_drives
import com.drdisagree.teledrive.resources.shell_expand_sidebar
import com.drdisagree.teledrive.resources.shell_music
import com.drdisagree.teledrive.resources.shell_pictures
import com.drdisagree.teledrive.resources.shell_places
import com.drdisagree.teledrive.resources.shell_shelf
import com.drdisagree.teledrive.resources.shell_shelf_subtitle
import com.drdisagree.teledrive.resources.trash
import com.drdisagree.teledrive.resources.transfers
import org.jetbrains.compose.resources.stringResource

/**
 * The Arke-style sidebar: places first, then drives (Telegram
 * channels as drives), then category sections gathering every file
 * of that kind in the active channel, then the remaining
 * collections. Collapses to an icon column (button, or automatically
 * in a narrow window) so the pane never squeezes its title.
 */
/**
 * True while a window material (Mica/Acrylic) is chosen: shell
 * chrome (sidebar, tab strip, status bar) goes frosted/translucent
 * so the choice is visible immediately, not only on the title bar
 * (field test A21: Acrylic "still, it's the same").
 */
val LocalShellMaterialActive =
    androidx.compose.runtime.staticCompositionLocalOf { false }

/** The chosen window material, for shell chrome translucency. */
val LocalShellMaterial =
    androidx.compose.runtime.staticCompositionLocalOf {
        com.drdisagree.teledrive.domain.model.WindowMaterial.NONE
    }

/**
 * How translucent each shell layer is per material. The backdrop
 * only shows where the app itself lets it through: before 2.1.3
 * the root and every screen painted opaque over the DWM backdrop,
 * so Mica/Acrylic changed nothing visible anywhere. Content stays
 * mostly solid so text remains readable; chrome lets the most
 * through. Pure; pinned by tests.
 */
data class ShellMaterialAlphas(
    val root: Float,
    val sidebar: Float,
    val chrome: Float,
    val content: Float,
    val container: Float
)

fun shellMaterialAlphas(
    material: com.drdisagree.teledrive.domain.model.WindowMaterial
): ShellMaterialAlphas = when (material) {
    com.drdisagree.teledrive.domain.model.WindowMaterial.NONE ->
        ShellMaterialAlphas(1f, 1f, 1f, 1f, 1f)
    com.drdisagree.teledrive.domain.model.WindowMaterial.MICA ->
        ShellMaterialAlphas(
            root = 0.72f, sidebar = 0.45f, chrome = 0.5f,
            content = 0.84f, container = 0.82f
        )
    com.drdisagree.teledrive.domain.model.WindowMaterial.ACRYLIC ->
        ShellMaterialAlphas(
            root = 0.55f, sidebar = 0.32f, chrome = 0.38f,
            content = 0.74f, container = 0.7f
        )
}

@Composable
internal fun ShellSidebar(
    expanded: Boolean,
    currentRoute: Route?,
    channels: List<DriveChannel>,
    itemDragState: ItemDragState,
    onNavigate: (Route) -> Unit,
    onOpenChannel: (DriveChannel) -> Unit,
    shelfCount: Int = 0,
    onOpenShelf: () -> Unit = {},
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val alphas = shellMaterialAlphas(LocalShellMaterial.current)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer
            .copy(alpha = alphas.sidebar),
        modifier = modifier
            .width(if (expanded) 232.dp else 64.dp)
            .fillMaxHeight()
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .middleMouseAutoscroll(scrollState)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SectionHeader(stringResource(Res.string.shell_places), expanded)
                    PlaceRow(
                        label = stringResource(Res.string.nav_home),
                        icon = Icons.Filled.Home,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF4F86F7),
                        selected = currentRoute == Route.Home,
                        expanded = expanded
                    ) { onNavigate(Route.Home) }
                    PlaceRow(
                        label = stringResource(Res.string.nav_files),
                        icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                        iconColor = androidx.compose.ui.graphics.Color(0xFFF4A62A),
                        selected = currentRoute is Route.Files,
                        expanded = expanded,
                        dropTargetId = "sidebar-files",
                        itemDragState = itemDragState,
                        onDrop = { payload ->
                            payload.onDropFolder(null, itemDragState.operation)
                        }
                    ) { onNavigate(Route.Files()) }
                    PlaceRow(
                        label = stringResource(Res.string.collection_favorites_title),
                        icon = Icons.Filled.Star,
                        iconColor = androidx.compose.ui.graphics.Color(0xFFF2B705),
                        selected = currentRoute.isCollection(CollectionType.FAVORITES),
                        expanded = expanded
                    ) { onNavigate(Route.Collection(CollectionType.FAVORITES.name)) }
                    // The Shelf is a place in the sidebar (A17):
                    // always reachable, count shown, empty or not.
                    PlaceRow(
                        label = stringResource(Res.string.shell_shelf),
                        subtitle = if (expanded && shelfCount > 0) {
                            stringResource(Res.string.shell_shelf_subtitle, shelfCount)
                        } else {
                            null
                        },
                        icon = Icons.Filled.BookmarkAdd,
                        iconColor = androidx.compose.ui.graphics.Color(0xFFD97706),
                        selected = false,
                        expanded = expanded
                    ) { onOpenShelf() }
                    PlaceRow(
                        label = stringResource(Res.string.nav_gallery),
                        icon = Icons.Filled.Photo,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF4F86F7),
                        selected = currentRoute == Route.Gallery ||
                            currentRoute is Route.GalleryAlbum,
                        expanded = expanded
                    ) { onNavigate(Route.Gallery) }
                    PlaceRow(
                        label = stringResource(Res.string.transfers),
                        icon = Icons.Filled.SwapVert,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF00A896),
                        selected = currentRoute == Route.Transfers,
                        expanded = expanded
                    ) { onNavigate(Route.Transfers) }
                    PlaceRow(
                        label = stringResource(Res.string.trash),
                        icon = Icons.Filled.Delete,
                        iconColor = androidx.compose.ui.graphics.Color(0xFFD64545),
                        selected = currentRoute == Route.Trash,
                        expanded = expanded,
                        dropTargetId = "sidebar-trash",
                        itemDragState = itemDragState,
                        onDrop = { payload -> payload.onDropTrash() }
                    ) { onNavigate(Route.Trash) }
                    PlaceRow(
                        label = stringResource(Res.string.nav_settings),
                        icon = Icons.Filled.Settings,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF8A93A6),
                        selected = currentRoute == Route.Settings ||
                            currentRoute is Route.SettingsSection,
                        expanded = expanded
                    ) { onNavigate(Route.Settings) }

                    Spacer(Modifier.height(10.dp))
                    SectionHeader(stringResource(Res.string.shell_drives), expanded)
                    channels.forEach { channel ->
                        PlaceRow(
                            label = channel.displayName,
                            subtitle = if (expanded) {
                                "${channel.fileCount} · ${Formatters.bytes(channel.storedBytes)}"
                            } else {
                                null
                            },
                            icon = Icons.Filled.Storage,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF5B7FA6),
                            selected = channel.isActive,
                            expanded = expanded
                        ) { onOpenChannel(channel) }
                    }
                    PlaceRow(
                        label = stringResource(Res.string.common_storage_channels),
                        icon = Icons.Filled.Storage,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF5B7FA6),
                        selected = currentRoute == Route.Channels,
                        expanded = expanded
                    ) { onNavigate(Route.Channels) }

                    Spacer(Modifier.height(10.dp))
                    SectionHeader(stringResource(Res.string.shell_categories), expanded)
                    PlaceRow(
                        label = stringResource(Res.string.common_category_documents),
                        icon = Icons.Filled.Description,
                        iconColor = androidx.compose.ui.graphics.Color(0xFFD97706),
                        selected = currentRoute.isCollection(CollectionType.DOCUMENTS),
                        expanded = expanded
                    ) { onNavigate(Route.Collection(CollectionType.DOCUMENTS.name)) }
                    PlaceRow(
                        label = stringResource(Res.string.shell_pictures),
                        icon = Icons.Filled.Image,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF4F86F7),
                        selected = currentRoute.isCollection(CollectionType.IMAGES),
                        expanded = expanded
                    ) { onNavigate(Route.Collection(CollectionType.IMAGES.name)) }
                    PlaceRow(
                        label = stringResource(Res.string.shell_music),
                        icon = Icons.Filled.MusicNote,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF00A896),
                        selected = currentRoute.isCollection(CollectionType.AUDIO),
                        expanded = expanded
                    ) { onNavigate(Route.Collection(CollectionType.AUDIO.name)) }
                    PlaceRow(
                        label = stringResource(Res.string.common_category_videos),
                        icon = Icons.Filled.Movie,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF9B5DE5),
                        selected = currentRoute.isCollection(CollectionType.VIDEOS),
                        expanded = expanded
                    ) { onNavigate(Route.Collection(CollectionType.VIDEOS.name)) }
                    PlaceRow(
                        label = stringResource(Res.string.common_category_archives),
                        icon = Icons.Filled.Archive,
                        iconColor = androidx.compose.ui.graphics.Color(0xFFF2617A),
                        selected = currentRoute.isCollection(CollectionType.ARCHIVES),
                        expanded = expanded
                    ) { onNavigate(Route.Collection(CollectionType.ARCHIVES.name)) }
                    PlaceRow(
                        label = stringResource(Res.string.shell_downloads),
                        icon = Icons.Filled.Download,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF3FA34D),
                        selected = currentRoute.isCollection(CollectionType.AVAILABLE_OFFLINE),
                        expanded = expanded
                    ) {
                        onNavigate(Route.Collection(CollectionType.AVAILABLE_OFFLINE.name))
                    }

                    Spacer(Modifier.height(10.dp))
                    SectionHeader(stringResource(Res.string.shell_collections), expanded)
                    PlaceRow(
                        label = stringResource(Res.string.collection_archived_title),
                        icon = Icons.Filled.Archive,
                        iconColor = androidx.compose.ui.graphics.Color(0xFFF2617A),
                        selected = currentRoute.isCollection(CollectionType.ARCHIVED),
                        expanded = expanded
                    ) { onNavigate(Route.Collection(CollectionType.ARCHIVED.name)) }
                    PlaceRow(
                        label = stringResource(Res.string.collection_hidden_title),
                        icon = Icons.Filled.VisibilityOff,
                        iconColor = androidx.compose.ui.graphics.Color(0xFF8A93A6),
                        selected = currentRoute.isCollection(CollectionType.HIDDEN),
                        expanded = expanded
                    ) { onNavigate(Route.Collection(CollectionType.HIDDEN.name)) }
                }
                DesktopVerticalScrollbar(
                    state = scrollState,
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                )
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TooltipIconButton(
                    tooltip = stringResource(
                        if (expanded) {
                            Res.string.shell_collapse_sidebar
                        } else {
                            Res.string.shell_expand_sidebar
                        }
                    ),
                    onClick = onToggleExpanded
                ) {
                    Icon(
                        if (expanded) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
                        contentDescription = stringResource(
                            if (expanded) {
                                Res.string.shell_collapse_sidebar
                            } else {
                                Res.string.shell_expand_sidebar
                            }
                        )
                    )
                }
            }
        }
    }
}

private fun Route?.isCollection(type: CollectionType): Boolean =
    this is Route.Collection && this.type == type.name

@Composable
private fun SectionHeader(label: String, expanded: Boolean) {
    if (!expanded) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        return
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 10.dp, top = 6.dp, bottom = 4.dp)
    )
}

@Composable
private fun PlaceRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    iconColor: androidx.compose.ui.graphics.Color? = null,
    expanded: Boolean,
    subtitle: String? = null,
    dropTargetId: String? = null,
    itemDragState: ItemDragState? = null,
    onDrop: ((DragPayload) -> Unit)? = null,
    onClick: () -> Unit
) {
    val hovered = dropTargetId != null && itemDragState?.hoverTargetId == dropTargetId
    val background = when {
        hovered -> MaterialTheme.colorScheme.primaryContainer
        selected -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    TooltipAnchor(tooltip = if (expanded) null else label) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(background)
                .then(
                    if (dropTargetId != null && itemDragState != null && onDrop != null) {
                        Modifier.itemDropTarget(itemDragState, dropTargetId, onDrop)
                    } else {
                        Modifier
                    }
                )
                .clickable(onClick = onClick)
                .semantics { contentDescription = label }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                // Colourful place icons (problem 23): each place
                // keeps its kind colour, selected or not.
                tint = iconColor ?: if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            if (expanded) {
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
