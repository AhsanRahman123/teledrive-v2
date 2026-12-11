package com.drdisagree.teledrive.presentation.components

class CollectionShortcuts(
    val onToggleSelect: ((Int) -> Unit)? = null,
    /**
     * Space on an item, when a preview surface claims it (DirectLook,
     * spec Part 4). When set, Space previews instead of toggling the
     * selection; when null, Space keeps its toggle-select meaning.
     */
    val onPreview: ((Int) -> Unit)? = null,
    val onSelectAll: (() -> Unit)? = null,
    val onDelete: ((Int) -> Unit)? = null,
    val onRename: ((Int) -> Unit)? = null,
    /** Alt+Enter — the Properties surface (spec §3.5). */
    val onProperties: ((Int) -> Unit)? = null,
    /** Ctrl+C — copy the selection (or the focused item) to the file clipboard. */
    val onCopy: ((Int) -> Unit)? = null,
    val onCut: ((Int) -> Unit)? = null,
    val onPaste: (() -> Unit)? = null,
    /** Ctrl+N — new folder in Files, new album in Gallery. */
    val onNewFolder: (() -> Unit)? = null,
    /** Ctrl+Z / Ctrl+Shift+Z (and Ctrl+Y) — undo/redo the last file operation here. */
    val onUndo: (() -> Unit)? = null,
    val onRedo: (() -> Unit)? = null,
    val onExpand: ((Int) -> Unit)? = null,
    val onCollapse: ((Int) -> Unit)? = null,
    val onBack: (() -> Unit)? = null,
    val onClear: (() -> Unit)? = null,
    /**
     * Shift+arrow/Home/End: extend the selection from the anchor
     * (where the run started) to the new focus. [reset] is true on
     * the first press of a run, when the surface must snapshot its
     * selection as the base the range is layered over; shrinking
     * the run then unselects exactly what fell out.
     */
    val onExtendSelection: ((range: IntRange, reset: Boolean) -> Unit)? = null
)
