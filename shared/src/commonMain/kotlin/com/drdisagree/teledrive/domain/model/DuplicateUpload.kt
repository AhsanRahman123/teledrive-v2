package com.drdisagree.teledrive.domain.model

/**
 * vc255: an upload source whose exact content (size + SHA-256) already
 * exists in the target drive. [locationPath] names where the existing
 * copy lives ("Drive root", "Alpha / Inner", "Trash / Alpha") so the
 * choice sheet can show it instead of silently refusing the upload.
 */
data class DuplicateMatch(
    val existing: DriveFile,
    val locationPath: String,
    val trashed: Boolean
)

/** The user's one choice for every duplicate in a batch. */
enum class DuplicateChoice {
    UPLOAD_ANYWAY,
    SKIP_DUPLICATES,
    CANCEL
}
