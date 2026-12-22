package com.drdisagree.teledrive.desktop.ui

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Guid
import com.sun.jna.platform.win32.Ole32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.ptr.PointerByReference
import java.awt.Window
import java.io.File

/**
 * The real Windows folder dialog: IFileOpenDialog with
 * FOS_PICKFOLDERS through JNA COM. This replaces the Swing
 * JFileChooser folder picker, which was a Java-drawn dialog
 * RustyFiles' Open/Save replacement could never intercept
 * and which looked foreign beside the AWT file dialog.
 * Through this route the Windows choice and the RustyFiles
 * choice (replacement on) both show the real dialog, and
 * the selection returns normally, multi-select included.
 *
 * Must run on the AWT event thread (modal, owner-parented),
 * like the native dialogs it replaces. Returns null when
 * the dialog cannot run at all (not Windows, COM failure)
 * so the caller falls back to our picker with a notice;
 * an empty list means the user cancelled.
 */
/**
 * CoInitializeEx balance rule (G9): S_OK and S_FALSE both
 * require a matching CoUninitialize; failures do not.
 */
internal fun comMustUninitialize(initHr: Int): Boolean =
    initHr == 0 || initHr == 1

/**
 * Multi-select read outcome (G9): items were selected but
 * every display-name read failed — that is dialog-unavailable
 * (null, caller falls back), not a user cancel (empty list).
 */
internal fun comResultsOrUnavailable(
    selectedCount: Int,
    paths: List<String>
): List<String>? =
    if (selectedCount > 0 && paths.isEmpty()) null else paths

/** Pure COM dialog plan (2.1.12), unit-testable off Windows. */
internal data class ComFileDialogPlan(
    val options: Int,
    /** "*.mp3;*.flac" filter spec, null = all files. */
    val filterSpec: String?,
    val filterLabel: String?,
    val defaultExtension: String?
)

internal fun normalizeDialogExtensions(
    extensions: Set<String>
): List<String> = extensions
    .map { it.trim().lowercase().removePrefix("*.").removePrefix(".") }
    .filter { ext -> ext.isNotEmpty() && ext.all { it.isLetterOrDigit() } }
    .distinct()
    .sorted()

internal fun comFileDialogPlan(
    multiSelect: Boolean,
    save: Boolean,
    extensions: Set<String>
): ComFileDialogPlan {
    val exts = normalizeDialogExtensions(extensions)
    var options = 0x00000040 or 0x00000800 // FORCEFILESYSTEM|PATHMUSTEXIST
    if (save) {
        options = options or 0x00000002 // OVERWRITEPROMPT
    } else {
        options = options or 0x00001000 // FILEMUSTEXIST
        if (multiSelect) options = options or 0x00000200
    }
    return ComFileDialogPlan(
        options = options,
        filterSpec = exts.takeIf { it.isNotEmpty() }
            ?.joinToString(";") { "*.$it" },
        filterLabel = exts.takeIf { it.isNotEmpty() }
            ?.joinToString(", ") { it.uppercase() },
        defaultExtension = exts.firstOrNull()
    )
}

internal object WindowsFolderDialog {

    // CLSID_FileOpenDialog / IID_IFileOpenDialog.
    private val clsidFileOpenDialog =
        Guid.CLSID("DC1C5A9C-E88A-4DDE-A5A1-60F82A20AEF7")
    private val iidFileOpenDialog =
        Guid.IID("D57C7288-D4AD-4768-BE02-9D969532D960")
    // CLSID_FileSaveDialog / IID_IFileSaveDialog.
    private val clsidFileSaveDialog =
        Guid.CLSID("C0B4E2F3-BA21-4773-8DBA-335EC946EB8B")
    private val iidFileSaveDialog =
        Guid.IID("84BCCD23-5FDE-4CDB-AEA4-AF64B83D78AB")

    private const val CLSCTX_INPROC_SERVER = 0x1
    private const val COINIT_APARTMENTTHREADED = 0x2

    // FILEOPENDIALOGOPTIONS.
    private const val FOS_PICKFOLDERS = 0x00000020
    private const val FOS_FORCEFILESYSTEM = 0x00000040
    private const val FOS_ALLOWMULTISELECT = 0x00000200
    private const val FOS_PATHMUSTEXIST = 0x00000800

    private const val SIGDN_FILESYSPATH = 0x80058000.toInt()
    private const val HRESULT_CANCELLED = 0x800704C7.toInt()

    // IFileDialog vtable indices (IUnknown 0-2, IModalWindow
    // Show 3, then IFileDialog in declaration order).
    private const val VT_RELEASE = 2
    private const val VT_SHOW = 3
    private const val VT_SET_FILE_TYPES = 4
    private const val VT_SET_OPTIONS = 9
    private const val VT_SET_FILE_NAME = 15
    private const val VT_SET_DEFAULT_EXTENSION = 22
    private const val VT_GET_RESULT = 20
    // IFileOpenDialog additions.
    private const val VT_GET_RESULTS = 27
    // IShellItem: GetDisplayName after BindToHandler,
    // GetParent, GetDisplayName, GetAttributes.
    private const val VT_ITEM_GET_DISPLAY_NAME = 5
    // IShellItemArray: GetCount, GetItemAt at the end.
    private const val VT_ARRAY_GET_COUNT = 7
    private const val VT_ARRAY_GET_ITEM_AT = 8

    fun pickFolders(
        owner: Window?,
        multiSelect: Boolean,
        startDirectory: File?
    ): List<String>? {
        if (!isWindows()) return null
        return runCatching {
            pickFoldersCom(owner, multiSelect, startDirectory)
        }.getOrNull()
    }

    /**
     * Real Windows file-open dialog (IFileOpenDialog), the
     * route RustyFiles' replacement intercepts (2.1.12: the
     * AWT dialog was never intercepted, so RustyFiles file
     * picks opened the old Windows dialog). Null = COM
     * unavailable (caller may AWT-fall-back); empty = cancel.
     */
    fun pickFiles(
        owner: Window?,
        multiSelect: Boolean,
        extensions: Set<String>,
        startDirectory: File?
    ): List<String>? {
        if (!isWindows()) return null
        val plan = comFileDialogPlan(multiSelect, false, extensions)
        return runCatching {
            runComDialog(
                clsidFileOpenDialog, iidFileOpenDialog,
                owner, multiSelect
            ) { dialog ->
                configure(dialog, plan, startDirectory, null)
            }
        }.getOrNull()
    }

    /** IFileSaveDialog save-name pick; same null/empty contract. */
    fun saveFile(
        owner: Window?,
        extensions: Set<String>,
        startDirectory: File?,
        suggestedName: String = ""
    ): List<String>? {
        if (!isWindows()) return null
        val plan = comFileDialogPlan(false, true, extensions)
        return runCatching {
            runComDialog(
                clsidFileSaveDialog, iidFileSaveDialog,
                owner, multiSelect = false
            ) { dialog ->
                configure(
                    dialog, plan, startDirectory,
                    suggestedName.takeIf { it.isNotBlank() }
                )
            }
        }.getOrNull()
    }

    private fun configure(
        dialog: Pointer,
        plan: ComFileDialogPlan,
        startDirectory: File?,
        fileName: String?
    ): Boolean {
        if (call(dialog, VT_SET_OPTIONS, plan.options) < 0) {
            return false
        }
        if (plan.filterSpec != null) {
            setFileTypes(
                dialog,
                plan.filterLabel ?: "Files",
                plan.filterSpec
            )
            plan.defaultExtension?.let { ext ->
                call(dialog, VT_SET_DEFAULT_EXTENSION, com.sun.jna.WString(ext))
            }
        }
        if (startDirectory != null && startDirectory.isDirectory) {
            setStartFolder(dialog, startDirectory)
        }
        if (fileName != null) {
            call(dialog, VT_SET_FILE_NAME, com.sun.jna.WString(fileName))
        }
        return true
    }

    /**
     * SetFileTypes with one COMDLG_FILTERSPEC (two LPCWSTR).
     * Memory stays referenced for the call's duration; the
     * dialog copies the strings.
     */
    private fun setFileTypes(
        dialog: Pointer,
        label: String,
        spec: String
    ) {
        val labelMem = Memory((label.length + 1) * 2L)
        labelMem.setWideString(0, label)
        val specMem = Memory((spec.length + 1) * 2L)
        specMem.setWideString(0, spec)
        val filterSpec = Memory(Native.POINTER_SIZE * 2L)
        filterSpec.setPointer(0, labelMem)
        filterSpec.setPointer(
            Native.POINTER_SIZE.toLong(), specMem
        )
        call(dialog, VT_SET_FILE_TYPES, 1, filterSpec)
    }

    private fun runComDialog(
        clsid: Guid.CLSID,
        iid: Guid.IID,
        owner: Window?,
        multiSelect: Boolean,
        configure: (Pointer) -> Boolean
    ): List<String>? {
        val initHr = Ole32.INSTANCE.CoInitializeEx(
            null, COINIT_APARTMENTTHREADED
        ).toInt()
        val mustUninitialize = comMustUninitialize(initHr)
        if (initHr < 0) return null
        var dialog: Pointer? = null
        try {
            val dialogRef = PointerByReference()
            val createHr = Ole32.INSTANCE.CoCreateInstance(
                clsid, null, CLSCTX_INPROC_SERVER, iid, dialogRef
            ).toInt()
            if (createHr < 0) return null
            dialog = dialogRef.value ?: return null
            if (!configure(dialog)) return null
            val ownerHwnd = owner?.let {
                runCatching { Native.getWindowPointer(it) }
                    .getOrNull()
            }
            val showHr = call(
                dialog, VT_SHOW,
                ownerHwnd?.let { WinDef.HWND(it) } ?: Pointer(0)
            )
            if (showHr == HRESULT_CANCELLED) return emptyList()
            if (showHr < 0) return null
            return if (multiSelect) {
                readResults(dialog)
            } else {
                readResult(dialog)?.let { listOf(it) }
            }
        } finally {
            dialog?.let { release(it) }
            if (mustUninitialize) Ole32.INSTANCE.CoUninitialize()
        }
    }

    private fun isWindows(): Boolean =
        System.getProperty("os.name")
            ?.contains("win", ignoreCase = true) == true

    private fun pickFoldersCom(
        owner: Window?,
        multiSelect: Boolean,
        startDirectory: File?
    ): List<String>? {
        val initHr = Ole32.INSTANCE.CoInitializeEx(
            null, COINIT_APARTMENTTHREADED
        ).toInt()
        // S_OK (0) and S_FALSE (1, already initialized) are
        // both successful inits that must be balanced with
        // CoUninitialize (G9); balancing only S_OK leaked a
        // refcount on every folder pick.
        val mustUninitialize = comMustUninitialize(initHr)
        if (initHr < 0) return null
        var dialog: Pointer? = null
        try {
            val dialogRef = PointerByReference()
            val createHr = Ole32.INSTANCE.CoCreateInstance(
                clsidFileOpenDialog,
                null,
                CLSCTX_INPROC_SERVER,
                iidFileOpenDialog,
                dialogRef
            ).toInt()
            if (createHr < 0) return null
            dialog = dialogRef.value ?: return null

            var options = FOS_PICKFOLDERS or
                FOS_FORCEFILESYSTEM or FOS_PATHMUSTEXIST
            if (multiSelect) options = options or FOS_ALLOWMULTISELECT
            if (call(dialog, VT_SET_OPTIONS, options) < 0) return null

            // Start folder is a nicety; failure just opens at
            // the dialog's own remembered place.
            if (startDirectory != null && startDirectory.isDirectory) {
                setStartFolder(dialog, startDirectory)
            }

            val ownerHwnd = owner?.let {
                runCatching { Native.getWindowPointer(it) }.getOrNull()
            }
            val showHr = call(
                dialog, VT_SHOW,
                ownerHwnd?.let { WinDef.HWND(it) } ?: Pointer(0)
            )
            if (showHr == HRESULT_CANCELLED) return emptyList()
            if (showHr < 0) return null

            return if (multiSelect) {
                readResults(dialog)
            } else {
                readResult(dialog)?.let { listOf(it) }
            }
        } finally {
            dialog?.let { release(it) }
            if (mustUninitialize) Ole32.INSTANCE.CoUninitialize()
        }
    }

    private fun setStartFolder(dialog: Pointer, folder: File) {
        // SHCreateItemFromParsingName -> IShellItem, then
        // IFileDialog::SetFolder (vtable 12).
        val itemRef = PointerByReference()
        val hr = Shell32Ex.INSTANCE.SHCreateItemFromParsingName(
            folder.absolutePath,
            null,
            Guid.IID("43826D1E-E718-42EE-BC55-A1E261C37BFE"),
            itemRef
        ).toInt()
        if (hr < 0) return
        val item = itemRef.value ?: return
        try {
            call(dialog, 12, item)
        } finally {
            release(item)
        }
    }

    private fun readResult(dialog: Pointer): String? {
        val itemRef = PointerByReference()
        if (call(dialog, VT_GET_RESULT, itemRef) < 0) return null
        val item = itemRef.value ?: return null
        try {
            return displayName(item)
        } finally {
            release(item)
        }
    }

    private fun readResults(dialog: Pointer): List<String>? {
        val arrayRef = PointerByReference()
        if (call(dialog, VT_GET_RESULTS, arrayRef) < 0) return null
        val array = arrayRef.value ?: return null
        try {
            val countRef = com.sun.jna.ptr.IntByReference()
            if (call(array, VT_ARRAY_GET_COUNT, countRef) < 0) {
                return null
            }
            val paths = mutableListOf<String>()
            for (index in 0 until countRef.value) {
                val itemRef = PointerByReference()
                if (call(
                        array, VT_ARRAY_GET_ITEM_AT, index, itemRef
                    ) < 0
                ) {
                    continue
                }
                val item = itemRef.value ?: continue
                try {
                    displayName(item)?.let { paths += it }
                } finally {
                    release(item)
                }
            }
            return comResultsOrUnavailable(countRef.value, paths)
        } finally {
            release(array)
        }
    }

    private fun displayName(item: Pointer): String? {
        val nameRef = PointerByReference()
        if (call(
                item, VT_ITEM_GET_DISPLAY_NAME,
                SIGDN_FILESYSPATH, nameRef
            ) < 0
        ) {
            return null
        }
        val namePointer = nameRef.value ?: return null
        try {
            return namePointer.getWideString(0)
        } finally {
            Ole32.INSTANCE.CoTaskMemFree(namePointer)
        }
    }

    /** Calls vtable slot [index] on COM object [self]; HRESULT. */
    private fun call(
        self: Pointer,
        index: Int,
        vararg args: Any?
    ): Int {
        val vtable = self.getPointer(0)
        val functionPointer = vtable.getPointer(index * Native.POINTER_SIZE.toLong())
        val function = com.sun.jna.Function.getFunction(
            functionPointer, com.sun.jna.Function.ALT_CONVENTION
        )
        val allArgs = arrayOfNulls<Any>(args.size + 1)
        allArgs[0] = self
        args.copyInto(allArgs, destinationOffset = 1)
        return function.invokeInt(allArgs)
    }

    private fun release(self: Pointer) {
        runCatching { call(self, VT_RELEASE) }
    }

    private interface Shell32Ex : com.sun.jna.Library {
        fun SHCreateItemFromParsingName(
            path: String,
            bindContext: Pointer?,
            riid: Guid.IID,
            item: PointerByReference
        ): WinNT.HRESULT

        companion object {
            val INSTANCE: Shell32Ex = Native.load(
                "shell32", Shell32Ex::class.java
            )
        }
    }
}
