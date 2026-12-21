package com.drdisagree.teledrive.domain.model

/**
 * Which folder/file picker desktop picking uses everywhere
 * (upload files/folders, save/download folder, lyrics, every
 * picker shape). [OURS] is the built-in picker: the default
 * and the fallback that is never removed — a missing or
 * misconfigured external app never blocks picking.
 * [WINDOWS] is the real Windows dialog. [RUSTYFILES] routes
 * through that same Windows dialog, which RustyFiles'
 * optional Open/Save dialog replacement intercepts when he
 * has it on. [ARKE] picks in Arke through its Integration
 * API with a confirm bar in our app.
 */
enum class FilePickerChoice {
    OURS,
    WINDOWS,
    RUSTYFILES,
    ARKE
}

/**
 * Stored-choice migration: a stored enum name wins; otherwise
 * the legacy `useNativeFilePicker` boolean maps true ->
 * [FilePickerChoice.WINDOWS], false/absent ->
 * [FilePickerChoice.OURS]. Unknown stored names fall back to
 * the legacy mapping instead of crashing or guessing.
 */
fun filePickerChoiceFromStored(
    stored: String?,
    legacyUseNativeFilePicker: Boolean?
): FilePickerChoice {
    val parsed = stored?.let { name ->
        FilePickerChoice.entries.firstOrNull { it.name == name }
    }
    if (parsed != null) return parsed
    return if (legacyUseNativeFilePicker == true) {
        FilePickerChoice.WINDOWS
    } else {
        FilePickerChoice.OURS
    }
}
