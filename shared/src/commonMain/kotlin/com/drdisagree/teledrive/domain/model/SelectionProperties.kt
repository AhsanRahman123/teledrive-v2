package com.drdisagree.teledrive.domain.model

/** One breakdown line: a content kind or a file type, with exact bytes. */
data class SelectionBreakdown(
    val label: String,
    val fileCount: Int,
    val totalBytes: Long
)

/** One of the largest files in a selection, by logical size. */
data class SelectionLargestFile(
    val name: String,
    val sizeBytes: Long
)

/**
 * Universal Properties for a selection, counted from the app index:
 * distinct live files covered (loose + folder trees, each once),
 * deep folder count, exact bytes, content and file-type breakdowns,
 * and the 20 largest files. Split files count once by logical size.
 */
data class SelectionProperties(
    val fileCount: Int = 0,
    val folderCount: Int = 0,
    val totalBytes: Long = 0L,
    val byCategory: List<SelectionBreakdown> = emptyList(),
    val byType: List<SelectionBreakdown> = emptyList(),
    val largest: List<SelectionLargestFile> = emptyList()
)

/** Minimal projected row the Properties count reads — never fat columns. */
data class SelectionPropertyFile(
    val name: String,
    val sizeBytes: Long,
    val category: FileCategory,
    val mimeType: String
)

fun selectionPropertiesOf(
    files: List<SelectionPropertyFile>,
    folderCount: Int
): SelectionProperties {
    fun breakdown(key: (SelectionPropertyFile) -> String) =
        files.groupBy(key)
            .map { (label, group) ->
                SelectionBreakdown(
                    label = label,
                    fileCount = group.size,
                    totalBytes = group.sumOf { it.sizeBytes }
                )
            }
            .sortedWith(
                compareByDescending<SelectionBreakdown> { it.totalBytes }
                    .thenBy { it.label }
            )
    return SelectionProperties(
        fileCount = files.size,
        folderCount = folderCount,
        totalBytes = files.sumOf { it.sizeBytes },
        byCategory = breakdown { it.category.name },
        byType = breakdown { file ->
            val extension = file.name.substringAfterLast('.', "")
                .lowercase()
                .takeIf { it.isNotEmpty() && it.length <= 12 }
            extension?.let { ".$it" } ?: file.mimeType.ifBlank { "unknown" }
        },
        largest = files
            .sortedWith(
                compareByDescending<SelectionPropertyFile> { it.sizeBytes }
                    .thenBy { it.name }
            )
            .take(20)
            .map { SelectionLargestFile(it.name, it.sizeBytes) }
    )
}
