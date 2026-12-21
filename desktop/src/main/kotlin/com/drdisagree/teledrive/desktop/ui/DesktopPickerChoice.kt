package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.domain.model.FilePickerChoice
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Pure decision logic for the picker-choice setting
 * (PC 2.1.10): Ours (default/fallback, never removed),
 * Windows, RustyFiles, Arke — for file AND folder picking
 * everywhere. Detection and dialogs live elsewhere; every
 * route/fallback/validation decision is made here so it is
 * unit-testable without Windows, Arke, or RustyFiles.
 *
 * Missing app never blocks picking and never falls back
 * silently: a fallback route always carries the notice that
 * names what is missing and the exact switch or official
 * install page.
 */

internal enum class PickerKind { FILES, FOLDERS }

internal data class PickerRequest(
    val kind: PickerKind,
    val multiSelect: Boolean,
    /** Save-name picking (lyrics export): needs a real save dialog. */
    val saveName: Boolean = false,
    /** Allowed file extensions, lower-case without dot; empty = any. */
    val extensions: Set<String> = emptySet()
)

/** RustyFiles install + Open/Save dialog replacement state. */
internal enum class RustyFilesState {
    NOT_INSTALLED,

    /** Installed, but its dialog replacement is off. */
    REPLACEMENT_OFF,

    /** HKCU CLSID overrides point at an existing RustyFiles DLL. */
    REPLACEMENT_ON,

    /** Overrides exist but the DLL is gone: dialogs can break. */
    REPLACEMENT_BROKEN
}

internal data class ArkeState(
    val exePath: String?
) {
    val installed: Boolean get() = exePath != null
}

internal enum class PickerNotice {
    NONE,
    RUSTYFILES_NOT_INSTALLED,
    RUSTYFILES_REPLACEMENT_OFF,
    RUSTYFILES_REPLACEMENT_BROKEN,
    ARKE_NOT_INSTALLED,

    /** Ours/Arke cannot do save-name; Windows dialog is used. */
    SAVE_NAME_NEEDS_WINDOWS,

    /** The Windows dialog could not run; our picker is used. */
    WINDOWS_DIALOG_UNAVAILABLE
}

internal enum class PickerRouteKind {
    OURS,
    WINDOWS_DIALOG,
    ARKE_CONFIRM
}

internal data class PickerRoute(
    val kind: PickerRouteKind,
    val notice: PickerNotice = PickerNotice.NONE,
    /** Arke exe for [PickerRouteKind.ARKE_CONFIRM]. */
    val arkeExePath: String? = null
)

/** Official install pages only — lookalike sites serve malware. */
internal const val ARKE_RELEASES_URL =
    "https://github.com/Koimsurai/Arke/releases"
internal const val RUSTYFILES_RELEASES_URL =
    "https://github.com/gelenmedya/rustyfiles/releases"

/**
 * The one route decision for a pick. RustyFiles shares the
 * Windows-dialog route (its COM replacement intercepts it);
 * Arke uses the Integration API confirm flow; save-name
 * picking can only be a real Windows save dialog, so Ours
 * and Arke fall back to it with a notice, never silently.
 */
internal fun decidePickerRoute(
    choice: FilePickerChoice,
    request: PickerRequest,
    rustyFiles: RustyFilesState,
    arke: ArkeState
): PickerRoute = when (choice) {
    FilePickerChoice.OURS -> if (request.saveName) {
        PickerRoute(
            PickerRouteKind.WINDOWS_DIALOG,
            PickerNotice.SAVE_NAME_NEEDS_WINDOWS
        )
    } else {
        PickerRoute(PickerRouteKind.OURS)
    }

    FilePickerChoice.WINDOWS ->
        PickerRoute(PickerRouteKind.WINDOWS_DIALOG)

    FilePickerChoice.RUSTYFILES -> when (rustyFiles) {
        RustyFilesState.REPLACEMENT_ON ->
            // The Windows dialog IS RustyFiles here.
            PickerRoute(PickerRouteKind.WINDOWS_DIALOG)
        RustyFilesState.REPLACEMENT_OFF -> PickerRoute(
            PickerRouteKind.WINDOWS_DIALOG,
            PickerNotice.RUSTYFILES_REPLACEMENT_OFF
        )
        RustyFilesState.NOT_INSTALLED -> PickerRoute(
            PickerRouteKind.OURS,
            PickerNotice.RUSTYFILES_NOT_INSTALLED
        )
        RustyFilesState.REPLACEMENT_BROKEN -> PickerRoute(
            PickerRouteKind.OURS,
            PickerNotice.RUSTYFILES_REPLACEMENT_BROKEN
        )
    }

    FilePickerChoice.ARKE -> when {
        request.saveName -> PickerRoute(
            PickerRouteKind.WINDOWS_DIALOG,
            PickerNotice.SAVE_NAME_NEEDS_WINDOWS
        )
        !arke.installed -> PickerRoute(
            PickerRouteKind.OURS,
            PickerNotice.ARKE_NOT_INSTALLED
        )
        else -> PickerRoute(
            PickerRouteKind.ARKE_CONFIRM,
            arkeExePath = arke.exePath
        )
    }
}

/**
 * RustyFiles state from detection facts: the InprocServer32
 * DLL paths registered under the HKCU CLSID overrides for
 * the Windows file-dialog classes, whether that DLL exists,
 * and whether RustyFiles itself is installed.
 */
internal fun rustyFilesState(
    overrideDllPaths: List<String?>,
    dllExists: (String) -> Boolean,
    installed: Boolean
): RustyFilesState {
    val dlls = overrideDllPaths.filterNotNull()
        .filter { it.contains("rusty", ignoreCase = true) }
    return when {
        // ON only when EVERY dialog class (Open and Save) is
        // overridden by an existing RustyFiles DLL (G4): one
        // working override + one broken/missing is partial,
        // named BROKEN, never claimed "on" while save picks
        // break underneath.
        dlls.isNotEmpty() &&
            dlls.size == overrideDllPaths.size &&
            dlls.all(dllExists) -> RustyFilesState.REPLACEMENT_ON
        dlls.isNotEmpty() -> RustyFilesState.REPLACEMENT_BROKEN
        installed -> RustyFilesState.REPLACEMENT_OFF
        else -> RustyFilesState.NOT_INSTALLED
    }
}

/** First existing candidate wins; order is the caller's priority. */
internal fun firstExistingPath(
    candidates: List<String?>,
    exists: (String) -> Boolean
): String? = candidates.filterNotNull()
    .map { it.trim().trim('"') }
    .filter { it.isNotEmpty() }
    .firstOrNull(exists)

/**
 * Exe path out of a registry command string such as
 * `"C:\...\arke.exe" "%1"` or `C:\...\arke.exe %1`.
 */
internal fun exePathFromCommand(command: String?): String? {
    val text = command?.trim().orEmpty()
    if (text.isEmpty()) return null
    if (text.startsWith("\"")) {
        val end = text.indexOf('"', startIndex = 1)
        if (end > 1) return text.substring(1, end)
        return null
    }
    val exeEnd = text.indexOf(".exe", ignoreCase = true)
    if (exeEnd >= 0) return text.substring(0, exeEnd + 4)
    return text.substringBefore(' ').takeIf { it.isNotEmpty() }
}

// -- Arke Integration API (JSON v1, additions only). --

internal data class ArkeSelection(
    /** Active pane folder path, null unless location kind is folder. */
    val activeFolder: String?,
    /** Full paths selected in the active pane, in list order. */
    val selection: List<String>
)

/**
 * Parses an `arke.exe --api {"v":1,"cmd":"state"}` reply:
 * the active window's active tab's active pane. Unknown
 * fields are ignored (additions-only API); an error reply,
 * wrong version, or malformed JSON returns null.
 */
internal fun parseArkeState(jsonText: String): ArkeSelection? {
    val root = runCatching {
        Json.parseToJsonElement(jsonText.trim()).jsonObject
    }.getOrNull() ?: return null
    if (root.intField("v") != 1) return null
    if (root["error"] != null) return null
    val windows = root["windows"] as? JsonArray ?: return null
    val window = windows.activeElement() ?: return ArkeSelection(null, emptyList())
    val tab = (window["tabs"] as? JsonArray)?.activeElement()
        ?: return ArkeSelection(null, emptyList())
    val pane = (tab["panes"] as? JsonArray)?.activeElement()
        ?: return ArkeSelection(null, emptyList())
    val location = pane["location"] as? JsonObject
    val activeFolder = if (location?.stringField("kind") == "folder") {
        location.stringField("path")
    } else {
        null
    }
    val selection = (pane["selection"] as? JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        .orEmpty()
    return ArkeSelection(activeFolder, selection)
}

private fun JsonArray.activeElement(): JsonObject? {
    val objects = mapNotNull { it as? JsonObject }
    return objects.firstOrNull {
        (it["active"] as? JsonPrimitive)?.booleanOrNull == true
    } ?: objects.firstOrNull()
}

private fun JsonObject.stringField(name: String): String? =
    (this[name] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.intField(name: String): Int? =
    (this[name] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

internal enum class ArkeRejectReason {
    EMPTY_SELECTION,
    TOO_MANY,
    WRONG_TYPE,
    NOT_FOUND,
    WRONG_EXTENSION,
    ARKE_UNAVAILABLE
}

internal sealed interface ArkeValidation {
    data class Accepted(val paths: List<String>) : ArkeValidation
    data class Rejected(
        val reason: ArkeRejectReason,
        val offending: List<String> = emptyList()
    ) : ArkeValidation
}

/**
 * Validates an Arke selection ourselves — Arke has no
 * picker mode, filters, or type enforcement. Wrong type,
 * missing paths, and wrong extensions reject the whole
 * selection (the confirm bar stays open so he can fix the
 * selection in Arke); nothing is silently filtered or
 * truncated. Folder picking with nothing selected takes
 * the active folder; file picking never does.
 */
internal fun validateArkeSelection(
    state: ArkeSelection,
    request: PickerRequest,
    exists: (String) -> Boolean,
    isDirectory: (String) -> Boolean
): ArkeValidation {
    val selected = state.selection.distinct()
    if (selected.isEmpty()) {
        val folder = state.activeFolder
        return if (request.kind == PickerKind.FOLDERS &&
            folder != null && exists(folder) && isDirectory(folder)
        ) {
            ArkeValidation.Accepted(listOf(folder))
        } else {
            ArkeValidation.Rejected(ArkeRejectReason.EMPTY_SELECTION)
        }
    }
    if (!request.multiSelect && selected.size > 1) {
        return ArkeValidation.Rejected(
            ArkeRejectReason.TOO_MANY, selected
        )
    }
    val missing = selected.filterNot(exists)
    if (missing.isNotEmpty()) {
        return ArkeValidation.Rejected(
            ArkeRejectReason.NOT_FOUND, missing
        )
    }
    val wrongType = selected.filter { path ->
        when (request.kind) {
            // Files multi (upload) takes files and folders
            // together, like our picker; single file is a file.
            PickerKind.FILES -> !request.multiSelect && isDirectory(path)
            PickerKind.FOLDERS -> !isDirectory(path)
        }
    }
    if (wrongType.isNotEmpty()) {
        return ArkeValidation.Rejected(
            ArkeRejectReason.WRONG_TYPE, wrongType
        )
    }
    if (request.kind == PickerKind.FILES &&
        request.extensions.isNotEmpty()
    ) {
        val wrongExtension = selected.filter { path ->
            !isDirectory(path) &&
                path.substringAfterLast('.', "")
                    .lowercase() !in request.extensions
        }
        if (wrongExtension.isNotEmpty()) {
            return ArkeValidation.Rejected(
                ArkeRejectReason.WRONG_EXTENSION, wrongExtension
            )
        }
    }
    return ArkeValidation.Accepted(selected)
}

/**
 * One pending-pick slot (G3): replacing the occupant answers
 * the displaced caller with the cancel value instead of
 * dropping its callback into a hang. Reassigning the same
 * pending pick (error retry) never answers it.
 */
internal class PickerPendingSlot<T>(
    private val cancelValue: T,
    private val answer: (T) -> Unit
) {
    var current: Any? = null
        private set

    fun replace(next: Any?) {
        val old = current
        if (old != null && old !== next) answer(cancelValue)
        current = next
    }
}
