package com.drdisagree.teledrive.data.local.entity

import com.drdisagree.teledrive.domain.model.FileCategory

/**
 * One GROUP BY bucket of the kind-chip aggregate: every file sharing
 * (category, mimeType, classification extension). [ext] is only ever
 * one of the extensions FileKind branches on, else null.
 */
data class KindCountRow(
    val category: FileCategory,
    val mimeType: String,
    val ext: String?,
    val tally: Int
)

/** Minimal folder row for building the id -> path map in one query. */
data class FolderPathRow(
    val id: String,
    val parentId: String?,
    val name: String
)
