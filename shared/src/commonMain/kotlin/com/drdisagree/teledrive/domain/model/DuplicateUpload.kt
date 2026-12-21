package com.drdisagree.teledrive.domain.model

/**
 * Exact-content match lookup for the in-app duplicate scan.
 * Uploads never consult this to block or skip (2026-12-21 rule):
 * files upload as-is, duplicates are reviewed later in-app.
 */
data class DuplicateMatch(
    val existing: DriveFile,
    val locationPath: String,
    val trashed: Boolean
)
