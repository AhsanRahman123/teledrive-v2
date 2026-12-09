package com.drdisagree.teledrive.presentation.tabs

import com.drdisagree.teledrive.presentation.navigation.Route

/** One open shell tab: a place the user can return to (Part 2 tabs). */
data class ShellTab(
    val id: Long,
    val route: Route
)

/**
 * Stable string keys for the routes a tab can hold. Only top-level
 * places and folder views are tabbable; detail routes (preview, note
 * editor, settings sections) belong to whichever tab they were opened
 * from and are never tabs themselves.
 */
object ShellRouteKeys {

    fun key(route: Route): String? = when (route) {
        Route.Home -> "home"
        is Route.Files -> "files:" + (route.folderId ?: "")
        Route.Gallery -> "gallery"
        is Route.GalleryAlbum -> null
        Route.Trash -> "trash"
        Route.Channels -> "channels"
        Route.Transfers -> "transfers"
        Route.Settings -> "settings"
        is Route.Collection -> "collection:" + route.type
        is Route.TaggedItems -> "tagged:" + route.colourKey
        is Route.Search -> "search:" + (route.folderId ?: "")
        else -> null
    }

    fun route(key: String): Route? = when {
        key == "home" -> Route.Home
        key.startsWith("files:") -> Route.Files(key.removePrefix("files:").ifEmpty { null })
        key == "gallery" -> Route.Gallery
        key == "trash" -> Route.Trash
        key == "channels" -> Route.Channels
        key == "transfers" -> Route.Transfers
        key == "settings" -> Route.Settings
        key.startsWith("collection:") -> Route.Collection(key.removePrefix("collection:"))
        key.startsWith("tagged:") -> Route.TaggedItems(key.removePrefix("tagged:"))
        key.startsWith("search:") -> Route.Search(key.removePrefix("search:").ifEmpty { null })
        else -> null
    }
}

/** The persisted desktop shell session (Part 2: full session restore). */
data class ShellSession(
    val tabs: List<Route>,
    val activeKey: String?,
    val closedKeys: List<String>,
    val splitOpen: Boolean,
    val paneKey: String?
)

/**
 * Line-based codec for [ShellSession], stored in one preferences
 * string. Decoding is tolerant: unknown or malformed lines are skipped
 * and an unrecognised session decodes to null (a fresh shell), never
 * to a crash. Per-folder view/sort/scroll state is NOT here — it lives
 * in the per-folder view memory, keyed by the same folder ids these
 * tabs restore.
 */
object ShellSessionCodec {

    private const val HEADER = "v1"

    fun encode(session: ShellSession): String = buildString {
        appendLine(HEADER)
        appendLine("active=" + (session.activeKey ?: ""))
        appendLine("split=" + if (session.splitOpen) "1" else "0")
        appendLine("pane=" + (session.paneKey ?: ""))
        session.tabs.forEach { route ->
            ShellRouteKeys.key(route)?.let { appendLine("tab=$it") }
        }
        session.closedKeys.forEach { appendLine("closed=$it") }
    }

    fun decode(text: String): ShellSession? {
        if (text.isBlank()) return null
        val lines = text.split('\n')
        if (lines.firstOrNull()?.trim() != HEADER) return null
        var activeKey: String? = null
        var splitOpen = false
        var paneKey: String? = null
        val tabs = mutableListOf<Route>()
        val closed = mutableListOf<String>()
        for (line in lines.drop(1)) {
            val separator = line.indexOf('=')
            if (separator <= 0) continue
            val value = line.substring(separator + 1)
            when (line.substring(0, separator)) {
                "active" -> activeKey = value.ifEmpty { null }
                "split" -> splitOpen = value == "1"
                "pane" -> paneKey = value.ifEmpty { null }
                "tab" -> ShellRouteKeys.route(value)?.let { tabs += it }
                "closed" -> if (ShellRouteKeys.route(value) != null) closed += value
            }
        }
        if (tabs.isEmpty()) return null
        return ShellSession(
            tabs = tabs,
            activeKey = activeKey,
            closedKeys = closed,
            splitOpen = splitOpen,
            paneKey = paneKey
        )
    }
}
