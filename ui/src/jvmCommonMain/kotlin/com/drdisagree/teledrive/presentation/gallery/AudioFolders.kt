package com.drdisagree.teledrive.presentation.gallery

import com.drdisagree.teledrive.core.files.FileKind
import com.drdisagree.teledrive.domain.model.AlbumSortField
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.presentation.preview.PreviewSequence

/**
 * vc263 Gallery Audio Folders (Pranto 2026-12-24): Audio is the audio-native
 * section; its Folders mode mirrors Albums cards but audio-only, as a nested
 * tree. Files stays managing, Albums stays viewing photos/videos only.
 *
 * Data contract: the only aggregate input is
 * `observeAlbums(categories=[AUDIO])` (direct-audio folders with count/cover,
 * trashed/hidden/archived/other-drive already excluded by that query) plus
 * one `observeAllFolders()` structure read. Ancestor closure, pruning and
 * subtree totals are computed here, in memory, O(folders + albums) — no
 * recursive CTE ever enters the paint path (vc262 lesson).
 */

data class AudioFolderNode(
    /** Null only for the pinned Drive-root card (root-level audio). */
    val folderId: String?,
    val name: String,
    /** Always-on small parent path ("Drive root" for top-level folders). */
    val parentPathLabel: String,
    /** Songs directly in this folder. */
    val directCount: Int,
    /**
     * Songs in this folder and below. Until decoration lands this equals
     * [directCount] (first paint never waits for subtree accumulation).
     */
    val subtreeCount: Int,
    val childIds: List<String>,
    val parentId: String? = null,
    /** The direct-audio aggregate row, when this folder directly holds audio. */
    val album: MediaAlbum?,
    val latestAt: Long,
    val totalBytes: Long,
    val latestAddedAt: Long
) {
    val isDriveRoot: Boolean get() = folderId == null

    /**
     * Card rendering reuses AlbumCard/AlbumGrid: subtree count on tree cards,
     * direct count on flat search results (labelled by the full path there),
     * always-on path label either way.
     */
    fun toCardAlbum(searchResult: Boolean = false): MediaAlbum {
        val base = album ?: MediaAlbum(
            folderId = folderId,
            name = name,
            itemCount = directCount,
            coverFileId = null,
            latestAt = latestAt,
            totalBytes = totalBytes,
            latestAddedAt = latestAddedAt
        )
        return base.copy(
            name = if (isDriveRoot) null else name,
            itemCount = if (searchResult) directCount else subtreeCount,
            locationLabel = if (searchResult && !isDriveRoot) {
                if (parentPathLabel == AUDIO_DRIVE_ROOT_LABEL) name
                else "$parentPathLabel${AUDIO_PATH_SEPARATOR}$name"
            } else {
                parentPathLabel
            }
        )
    }
}

data class AudioFolderTree(
    /** Top-level branches; Drive root pinned first when root audio exists. */
    val roots: List<AudioFolderNode>,
    val byId: Map<String, AudioFolderNode>,
    /** False on the first (direct-counts-only) emission. */
    val decorated: Boolean
) {
    fun node(folderId: String?): AudioFolderNode? =
        if (folderId == null) roots.firstOrNull { it.isDriveRoot } else byId[folderId]

    fun childrenOf(folderId: String?): List<AudioFolderNode> =
        node(folderId)?.childIds?.mapNotNull { byId[it] } ?: emptyList()

    /** Ancestors from the top-level branch down to [folderId] itself. */
    fun breadcrumb(folderId: String?): List<AudioFolderNode> {
        if (folderId == null) return emptyList()
        val chain = ArrayDeque<AudioFolderNode>()
        var current = byId[folderId]
        val seen = mutableSetOf<String>()
        while (current != null && seen.add(current.folderId.orEmpty())) {
            chain.addFirst(current)
            current = current.parentId?.let { byId[it] }
        }
        return chain.toList()
    }

    /** Flat folder search: name match at any depth, one tap to the folder. */
    fun search(query: String): List<AudioFolderNode> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        val rootHit = roots.firstOrNull { it.isDriveRoot }
            ?.takeIf { AUDIO_DRIVE_ROOT_LABEL.contains(needle, ignoreCase = true) }
        val hits = byId.values
            .filter { it.name.contains(needle, ignoreCase = true) }
            .sortedWith(
                compareBy<AudioFolderNode, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                    .thenBy<AudioFolderNode, String>(String.CASE_INSENSITIVE_ORDER) { it.parentPathLabel }
                    .thenBy { it.folderId.orEmpty() }
            )
        return listOfNotNull(rootHit) + hits
    }
}

fun buildAudioFolderTree(
    albums: List<MediaAlbum>,
    folders: List<DriveFolder>,
    decorateSubtree: Boolean = true
): AudioFolderTree {
    val foldersById = folders.associateBy { it.id }
    val directByFolder = albums.filter { it.folderId != null }
        .associateBy { it.folderId!! }
    val rootAlbum = albums.firstOrNull { it.folderId == null }

    // Ancestor closure of every direct-audio folder; branches with no audio
    // anywhere below never enter the set, so they are pruned by construction.
    val included = mutableSetOf<String>()
    for (folderId in directByFolder.keys) {
        var current: String? = folderId
        val seen = mutableSetOf<String>()
        while (current != null && seen.add(current)) {
            if (!included.add(current)) break
            current = foldersById[current]?.parentId
        }
    }

    val childIds = mutableMapOf<String, MutableList<String>>()
    val rootIds = mutableListOf<String>()
    for (id in included) {
        val parentId = foldersById[id]?.parentId
        if (parentId != null && parentId in included) {
            childIds.getOrPut(parentId) { mutableListOf() }.add(id)
        } else {
            rootIds.add(id)
        }
    }

    // Subtree totals bottom-up (post-order), cover/date/size decoration from
    // the newest direct aggregate in the subtree so branch cards (no direct
    // audio) still show a cover and sort honestly.
    val subtreeCount = mutableMapOf<String, Int>()
    val coverAlbum = mutableMapOf<String, MediaAlbum?>()
    val latestAt = mutableMapOf<String, Long>()
    val totalBytes = mutableMapOf<String, Long>()
    val latestAddedAt = mutableMapOf<String, Long>()

    fun accumulate(id: String, seen: MutableSet<String>): Int {
        subtreeCount[id]?.let { return it }
        if (!seen.add(id)) return 0
        val own = directByFolder[id]
        var count = own?.itemCount ?: 0
        var bestCover = own
        var newest = own?.latestAt ?: 0L
        var bytes = own?.totalBytes ?: 0L
        var added = own?.latestAddedAt ?: 0L
        for (child in childIds[id].orEmpty()) {
            count += accumulate(child, seen)
            val childCover = coverAlbum[child]
            if (childCover != null &&
                (bestCover == null || childCover.latestAt > bestCover.latestAt)
            ) {
                bestCover = childCover
            }
            newest = maxOf(newest, latestAt[child] ?: 0L)
            bytes += totalBytes[child] ?: 0L
            added = maxOf(added, latestAddedAt[child] ?: 0L)
        }
        seen.remove(id)
        subtreeCount[id] = count
        coverAlbum[id] = bestCover
        latestAt[id] = newest
        totalBytes[id] = bytes
        latestAddedAt[id] = added
        return count
    }
    for (id in included) accumulate(id, mutableSetOf())

    fun nodeFor(id: String): AudioFolderNode {
        val folder = foldersById[id]
        val own = directByFolder[id]
        val parentId = folder?.parentId
        val parentPath = if (parentId == null) {
            AUDIO_DRIVE_ROOT_LABEL
        } else {
            audioFolderPath(parentId, foldersById) ?: AUDIO_DRIVE_ROOT_LABEL
        }
        return AudioFolderNode(
            folderId = id,
            name = folder?.name ?: own?.name ?: "Unknown folder",
            parentPathLabel = parentPath,
            directCount = own?.itemCount ?: 0,
            subtreeCount = if (decorateSubtree) {
                subtreeCount[id] ?: (own?.itemCount ?: 0)
            } else {
                own?.itemCount ?: 0
            },
            childIds = childIds[id].orEmpty().toList(),
            parentId = parentId?.takeIf { it in included },
            album = (own ?: coverAlbum[id])?.copy(folderId = id),
            latestAt = latestAt[id] ?: 0L,
            totalBytes = totalBytes[id] ?: 0L,
            latestAddedAt = latestAddedAt[id] ?: 0L
        )
    }

    val byId = included.associateWith { nodeFor(it) }
    val roots = buildList {
        if (rootAlbum != null && rootAlbum.itemCount > 0) {
            add(
                AudioFolderNode(
                    folderId = null,
                    name = AUDIO_DRIVE_ROOT_LABEL,
                    parentPathLabel = AUDIO_DRIVE_ROOT_LABEL,
                    directCount = rootAlbum.itemCount,
                    subtreeCount = rootAlbum.itemCount,
                    childIds = emptyList(),
                    album = rootAlbum,
                    latestAt = rootAlbum.latestAt,
                    totalBytes = rootAlbum.totalBytes,
                    latestAddedAt = rootAlbum.latestAddedAt
                )
            )
        }
        addAll(rootIds.mapNotNull { byId[it] })
    }
    return AudioFolderTree(roots = roots, byId = byId, decorated = decorateSubtree)
}

/**
 * Sibling order for audio folder cards: the Albums field set, persisted
 * separately from Albums. Drive root stays pinned first under every sort.
 * ITEM_COUNT sorts by the count the card shows (subtree).
 */
fun sortAudioFolderNodes(
    nodes: List<AudioFolderNode>,
    field: AlbumSortField,
    direction: SortDirection
): List<AudioFolderNode> {
    val (pinned, rest) = nodes.partition { it.isDriveRoot }
    val ascending: Comparator<AudioFolderNode> = when (field) {
        AlbumSortField.NAME ->
            compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        AlbumSortField.SIZE -> compareBy { it.totalBytes }
        AlbumSortField.DATE_MODIFIED -> compareBy { it.latestAt }
        AlbumSortField.DATE_ADDED -> compareBy { it.latestAddedAt }
        AlbumSortField.ITEM_COUNT -> compareBy { it.subtreeCount }
    }
    val primary = if (direction == SortDirection.ASCENDING) {
        ascending
    } else {
        ascending.reversed()
    }
    return pinned + rest.sortedWith(
        primary
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            .thenBy { it.folderId.orEmpty() }
    )
}

/**
 * THE single queue-sequence builder for every Audio Folders entry point
 * (tap song, Play all, search-filtered tap, explicit
 * Play-all-in-subfolders). The queue can never leave the opened folder's
 * audio: folderId + filterByFolder + [AUDIO] + AUDIO kind scope,
 * subfolders only when explicitly requested. Shuffle on PC is an
 * explicit shuffled fileIds sequence built by the ViewModel from exactly
 * this scope's ids (set equality by construction).
 */
fun audioFolderSequence(
    folderId: String?,
    sortField: FileSortField,
    sortDirection: SortDirection,
    nameQuery: String?,
    subtree: Boolean,
    showHidden: Boolean = false,
    showArchived: Boolean = false
): PreviewSequence = PreviewSequence(
    folderId = folderId,
    filterByFolder = true,
    nameQuery = nameQuery?.takeIf { it.isNotBlank() },
    categories = listOf(FileCategory.AUDIO),
    sortField = sortField,
    sortDirection = sortDirection,
    includeSubfolders = subtree,
    showHidden = showHidden,
    showArchived = showArchived,
    queueScope = com.drdisagree.teledrive.domain.model.QueueScope.ofKind(
        FileKind.AUDIO
    )
)

/** Hidden/archived visibility for one gallery listing or queue. */
data class GalleryVisibility(
    val showHidden: Boolean,
    val showArchived: Boolean
)

/**
 * H4 scope: hidden/archived material shows ONLY inside a folder the
 * user explicitly opened that is itself hidden (flag or dot name,
 * e.g. ".adult") or archived — the Files rule
 * (folder.isHidden/isArchived). A normal album/audio folder, the
 * Albums/Audio roots and global search keep hidden material out;
 * the blanket showHidden of the first 2.1.19 cut leaked it into
 * every folder listing and queue.
 */
fun galleryFolderVisibility(
    folderScoped: Boolean,
    folderHidden: Boolean,
    folderArchived: Boolean,
    title: String?,
    globalAudioSearch: Boolean
): GalleryVisibility {
    if (!folderScoped || globalAudioSearch) {
        return GalleryVisibility(showHidden = false, showArchived = false)
    }
    return GalleryVisibility(
        showHidden = folderHidden || title?.startsWith(".") == true,
        showArchived = folderArchived
    )
}

/**
 * H5 parity: a non-blank query in a Gallery Audio context (Audio
 * tab in either mode, or inside an audio folder) is a Files-style
 * global song search across every folder, not a folder-subtree
 * search. Clearing the query returns to the folder/root listing.
 */
fun isGlobalAudioSearch(
    query: String,
    isAudioFolderView: Boolean,
    tab: GalleryTab,
    isAlbumView: Boolean = false
): Boolean = query.isNotBlank() && !isAlbumView &&
    (isAudioFolderView || tab == GalleryTab.AUDIO)

/** Queue for global Gallery Audio search: exactly the results. */
fun audioSearchSequence(
    query: String,
    sortField: FileSortField,
    sortDirection: SortDirection
): PreviewSequence = PreviewSequence(
    folderId = null,
    filterByFolder = false,
    nameQuery = query.trim().takeIf { it.isNotBlank() },
    categories = listOf(FileCategory.AUDIO),
    sortField = sortField,
    sortDirection = sortDirection,
    includeSubfolders = false,
    showHidden = false,
    showArchived = false,
    queueScope = com.drdisagree.teledrive.domain.model.QueueScope.ofKind(
        FileKind.AUDIO
    )
)

const val AUDIO_DRIVE_ROOT_LABEL = "Drive root"
const val AUDIO_PATH_SEPARATOR = " / "

/** Ancestor path of [folderId] from the folder structure read. */
internal fun audioFolderPath(
    folderId: String,
    foldersById: Map<String, DriveFolder>
): String? {
    val segments = ArrayDeque<String>()
    val visited = mutableSetOf<String>()
    var currentId: String? = folderId
    while (currentId != null && visited.add(currentId)) {
        val folder = foldersById[currentId] ?: break
        segments.addFirst(folder.name)
        currentId = folder.parentId
    }
    return segments.takeIf { it.isNotEmpty() }
        ?.joinToString(AUDIO_PATH_SEPARATOR)
}

/**
 * Separation rule (2.1.19, mixed folders): Albums and album views
 * are photos/videos only, never audio; Audio and audio-folder
 * views are songs only. One helper so spec, queue and tests agree.
 */
fun galleryCategories(
    tab: GalleryTab,
    isAudioFolderView: Boolean,
    isAlbumView: Boolean
): List<FileCategory> = when {
    isAudioFolderView -> listOf(FileCategory.AUDIO)
    isAlbumView -> listOf(FileCategory.IMAGE, FileCategory.VIDEO)
    tab == GalleryTab.PHOTOS -> listOf(FileCategory.IMAGE)
    tab == GalleryTab.VIDEOS -> listOf(FileCategory.VIDEO)
    tab == GalleryTab.AUDIO -> listOf(FileCategory.AUDIO)
    else -> listOf(FileCategory.IMAGE, FileCategory.VIDEO)
}
