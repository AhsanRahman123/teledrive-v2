package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.domain.model.FilePickerChoice
import com.drdisagree.teledrive.domain.model.filePickerChoiceFromStored
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PC 2.1.10 picker choice: Ours (default/fallback) /
 * Windows / RustyFiles / Arke for file and folder picking
 * everywhere. Missing app never blocks picking and never
 * falls back silently; Arke selections are validated by us.
 */
class DesktopPickerChoiceTest {

    private val files = PickerRequest(PickerKind.FILES, multiSelect = true)
    private val file = PickerRequest(PickerKind.FILES, multiSelect = false)
    private val folders = PickerRequest(PickerKind.FOLDERS, multiSelect = true)
    private val folder = PickerRequest(PickerKind.FOLDERS, multiSelect = false)
    private val save = PickerRequest(
        PickerKind.FILES, multiSelect = false, saveName = true
    )
    private val arkeInstalled = ArkeState("C:/Arke/arke.exe")
    private val arkeMissing = ArkeState(null)

    // -- Choice migration. --

    @Test
    fun `legacy boolean migrates to windows or ours`() {
        assertEquals(
            FilePickerChoice.WINDOWS,
            filePickerChoiceFromStored(null, legacyUseNativeFilePicker = true)
        )
        assertEquals(
            FilePickerChoice.OURS,
            filePickerChoiceFromStored(null, legacyUseNativeFilePicker = false)
        )
        assertEquals(
            FilePickerChoice.OURS,
            filePickerChoiceFromStored(null, legacyUseNativeFilePicker = null)
        )
    }

    @Test
    fun `stored choice wins over legacy boolean`() {
        assertEquals(
            FilePickerChoice.ARKE,
            filePickerChoiceFromStored("ARKE", legacyUseNativeFilePicker = true)
        )
        assertEquals(
            FilePickerChoice.RUSTYFILES,
            filePickerChoiceFromStored("RUSTYFILES", legacyUseNativeFilePicker = false)
        )
        assertEquals(
            FilePickerChoice.OURS,
            filePickerChoiceFromStored("OURS", legacyUseNativeFilePicker = true)
        )
    }

    @Test
    fun `unknown stored choice falls back to legacy mapping`() {
        assertEquals(
            FilePickerChoice.WINDOWS,
            filePickerChoiceFromStored("SOMETHING", legacyUseNativeFilePicker = true)
        )
        assertEquals(
            FilePickerChoice.OURS,
            filePickerChoiceFromStored("", legacyUseNativeFilePicker = null)
        )
    }

    // -- Route decisions: each choice x file/folder. --

    @Test
    fun `ours routes file and folder to the built in picker`() {
        for (request in listOf(files, file, folders, folder)) {
            val route = decidePickerRoute(
                FilePickerChoice.OURS, request,
                RustyFilesState.NOT_INSTALLED, arkeMissing
            )
            assertEquals(PickerRouteKind.OURS, route.kind)
            assertEquals(PickerNotice.NONE, route.notice)
        }
    }

    @Test
    fun `windows routes file and folder to the windows dialog`() {
        for (request in listOf(files, file, folders, folder, save)) {
            val route = decidePickerRoute(
                FilePickerChoice.WINDOWS, request,
                RustyFilesState.NOT_INSTALLED, arkeMissing
            )
            assertEquals(PickerRouteKind.WINDOWS_DIALOG, route.kind)
            assertEquals(PickerNotice.NONE, route.notice)
        }
    }

    @Test
    fun `rustyfiles replacement on is the windows dialog route`() {
        for (request in listOf(files, folders, save)) {
            val route = decidePickerRoute(
                FilePickerChoice.RUSTYFILES, request,
                RustyFilesState.REPLACEMENT_ON, arkeMissing
            )
            assertEquals(PickerRouteKind.WINDOWS_DIALOG, route.kind)
            assertEquals(PickerNotice.NONE, route.notice)
        }
    }

    @Test
    fun `rustyfiles replacement off names the switch, never silent`() {
        val route = decidePickerRoute(
            FilePickerChoice.RUSTYFILES, folders,
            RustyFilesState.REPLACEMENT_OFF, arkeMissing
        )
        assertEquals(PickerRouteKind.WINDOWS_DIALOG, route.kind)
        assertEquals(
            PickerNotice.RUSTYFILES_REPLACEMENT_OFF, route.notice
        )
    }

    @Test
    fun `rustyfiles absent falls back to ours with install notice`() {
        for (request in listOf(files, folders)) {
            val route = decidePickerRoute(
                FilePickerChoice.RUSTYFILES, request,
                RustyFilesState.NOT_INSTALLED, arkeMissing
            )
            assertEquals(PickerRouteKind.OURS, route.kind)
            assertEquals(
                PickerNotice.RUSTYFILES_NOT_INSTALLED, route.notice
            )
        }
        assertTrue(RUSTYFILES_RELEASES_URL.startsWith("https://github.com/"))
    }

    @Test
    fun `rustyfiles broken replacement falls back to ours`() {
        val route = decidePickerRoute(
            FilePickerChoice.RUSTYFILES, files,
            RustyFilesState.REPLACEMENT_BROKEN, arkeMissing
        )
        assertEquals(PickerRouteKind.OURS, route.kind)
        assertEquals(
            PickerNotice.RUSTYFILES_REPLACEMENT_BROKEN, route.notice
        )
    }

    @Test
    fun `arke installed routes file and folder to confirm flow`() {
        for (request in listOf(files, file, folders, folder)) {
            val route = decidePickerRoute(
                FilePickerChoice.ARKE, request,
                RustyFilesState.NOT_INSTALLED, arkeInstalled
            )
            assertEquals(PickerRouteKind.ARKE_CONFIRM, route.kind)
            assertEquals("C:/Arke/arke.exe", route.arkeExePath)
            assertEquals(PickerNotice.NONE, route.notice)
        }
    }

    @Test
    fun `arke absent falls back to ours with install notice`() {
        for (request in listOf(files, folders)) {
            val route = decidePickerRoute(
                FilePickerChoice.ARKE, request,
                RustyFilesState.NOT_INSTALLED, arkeMissing
            )
            assertEquals(PickerRouteKind.OURS, route.kind)
            assertEquals(PickerNotice.ARKE_NOT_INSTALLED, route.notice)
        }
        assertEquals(
            "https://github.com/Koimsurai/Arke/releases",
            ARKE_RELEASES_URL
        )
    }

    @Test
    fun `save name needs windows dialog for ours and arke`() {
        for (choice in listOf(FilePickerChoice.OURS, FilePickerChoice.ARKE)) {
            val route = decidePickerRoute(
                choice, save,
                RustyFilesState.REPLACEMENT_ON, arkeInstalled
            )
            assertEquals(PickerRouteKind.WINDOWS_DIALOG, route.kind)
            assertEquals(
                PickerNotice.SAVE_NAME_NEEDS_WINDOWS, route.notice
            )
        }
    }

    // -- Detection-state decisions. --

    @Test
    fun `rustyfiles state from override dll facts`() {
        val dll = "C:/Users/x/AppData/Local/rustyfiles/current/rf-dialog.dll"
        assertEquals(
            RustyFilesState.REPLACEMENT_ON,
            rustyFilesState(listOf(dll), dllExists = { true }, installed = true)
        )
        assertEquals(
            RustyFilesState.REPLACEMENT_BROKEN,
            rustyFilesState(listOf(dll), dllExists = { false }, installed = false)
        )
        assertEquals(
            RustyFilesState.REPLACEMENT_OFF,
            rustyFilesState(listOf(null, null), dllExists = { true }, installed = true)
        )
        assertEquals(
            RustyFilesState.NOT_INSTALLED,
            rustyFilesState(emptyList(), dllExists = { true }, installed = false)
        )
        // Partial override (Open on, Save missing) is BROKEN,
        // never claimed ON (G4).
        assertEquals(
            RustyFilesState.REPLACEMENT_BROKEN,
            rustyFilesState(
                listOf(dll, null), dllExists = { true }, installed = true
            )
        )
        assertEquals(
            RustyFilesState.REPLACEMENT_ON,
            rustyFilesState(
                listOf(dll, dll), dllExists = { true }, installed = true
            )
        )
        // Another app's override is not RustyFiles replacement.
        assertEquals(
            RustyFilesState.REPLACEMENT_OFF,
            rustyFilesState(
                listOf("C:/Other/dialog.dll"),
                dllExists = { true }, installed = true
            )
        )
    }

    @Test
    fun `exe path from registry command strings`() {
        assertEquals(
            "C:\\Program Files\\Arke\\arke.exe",
            exePathFromCommand("\"C:\\Program Files\\Arke\\arke.exe\" \"%1\"")
        )
        assertEquals(
            "C:\\Arke\\arke.exe",
            exePathFromCommand("C:\\Arke\\arke.exe %1")
        )
        assertNull(exePathFromCommand(null))
        assertNull(exePathFromCommand(""))
    }

    @Test
    fun `first existing candidate wins in priority order`() {
        assertEquals(
            "C:/b/arke.exe",
            firstExistingPath(
                listOf(null, "C:/a/arke.exe", "C:/b/arke.exe")
            ) { it == "C:/b/arke.exe" }
        )
        assertNull(firstExistingPath(listOf("C:/a/arke.exe")) { false })
    }

    // -- Arke state JSON parse (Integration API v1). --

    @Test
    fun `arke state parses active pane selection and folder`() {
        val json = """
            {"v":1,"windows":[
              {"hwnd":"0x1A2B3C","active":true,"tabs":[
                {"active":true,"panes":[
                  {"active":true,
                   "location":{"kind":"folder","path":"D:\\Work"},
                   "selection":["D:\\Work\\report.docx","D:\\Work\\notes.txt"]},
                  {"active":false,
                   "location":{"kind":"folder","path":"E:\\Backup"},
                   "selection":[]}
                ]},
                {"active":false,"panes":[
                  {"active":true,"location":{"kind":"home"},"selection":[]}
                ]}
              ]}
            ]}
        """.trimIndent()
        val state = parseArkeState(json)
        assertEquals("D:\\Work", state?.activeFolder)
        assertEquals(
            listOf("D:\\Work\\report.docx", "D:\\Work\\notes.txt"),
            state?.selection
        )
    }

    @Test
    fun `arke state with no windows is empty selection`() {
        val state = parseArkeState("""{"v":1,"windows":[]}""")
        assertEquals(null, state?.activeFolder)
        assertEquals(emptyList<String>(), state?.selection)
    }

    @Test
    fun `arke non folder location has no active folder`() {
        val json = """
            {"v":1,"windows":[{"active":true,"tabs":[
              {"active":true,"panes":[
                {"active":true,"location":{"kind":"recycle_bin"},
                 "selection":[]}
              ]}
            ]}]}
        """.trimIndent()
        assertNull(parseArkeState(json)?.activeFolder)
    }

    @Test
    fun `arke error reply and bad json parse to null`() {
        assertNull(
            parseArkeState(
                """{"v":1,"error":{"code":"unavailable","message":"x"}}"""
            )
        )
        assertNull(parseArkeState("not json"))
        assertNull(parseArkeState("""{"v":2,"windows":[]}"""))
    }

    // -- Arke selection validation. --

    private fun validate(
        selection: List<String>,
        request: PickerRequest,
        activeFolder: String? = "D:/Work",
        dirs: Set<String> = setOf("D:/Work", "D:/Work/photos"),
        missing: Set<String> = emptySet()
    ): ArkeValidation = validateArkeSelection(
        ArkeSelection(activeFolder, selection),
        request,
        exists = { it !in missing },
        isDirectory = { it in dirs }
    )

    @Test
    fun `arke valid files and folders accepted`() {
        assertEquals(
            ArkeValidation.Accepted(
                listOf("D:/Work/a.txt", "D:/Work/photos")
            ),
            validate(listOf("D:/Work/a.txt", "D:/Work/photos"), files)
        )
        assertEquals(
            ArkeValidation.Accepted(listOf("D:/Work/photos")),
            validate(listOf("D:/Work/photos"), folders)
        )
    }

    @Test
    fun `arke wrong type rejected for folder and single file`() {
        val folderPick = validate(listOf("D:/Work/a.txt"), folder)
        assertTrue(folderPick is ArkeValidation.Rejected)
        assertEquals(
            ArkeRejectReason.WRONG_TYPE,
            (folderPick as ArkeValidation.Rejected).reason
        )
        val filePick = validate(listOf("D:/Work/photos"), file)
        assertEquals(
            ArkeRejectReason.WRONG_TYPE,
            (filePick as ArkeValidation.Rejected).reason
        )
    }

    @Test
    fun `arke missing path rejected not filtered`() {
        val result = validate(
            listOf("D:/Work/a.txt", "D:/Work/gone.txt"),
            files,
            missing = setOf("D:/Work/gone.txt")
        )
        assertEquals(
            ArkeRejectReason.NOT_FOUND,
            (result as ArkeValidation.Rejected).reason
        )
        assertEquals(listOf("D:/Work/gone.txt"), result.offending)
    }

    @Test
    fun `arke wrong extension rejected`() {
        val lyrics = PickerRequest(
            PickerKind.FILES, multiSelect = false,
            extensions = setOf("lrc", "txt")
        )
        val result = validate(listOf("D:/Work/song.mp3"), lyrics)
        assertEquals(
            ArkeRejectReason.WRONG_EXTENSION,
            (result as ArkeValidation.Rejected).reason
        )
        assertTrue(
            validate(listOf("D:/Work/song.LRC"), lyrics)
                is ArkeValidation.Accepted
        )
    }

    @Test
    fun `arke empty selection folder takes active folder file rejects`() {
        assertEquals(
            ArkeValidation.Accepted(listOf("D:/Work")),
            validate(emptyList(), folder)
        )
        assertEquals(
            ArkeValidation.Accepted(listOf("D:/Work")),
            validate(emptyList(), folders)
        )
        val fileResult = validate(emptyList(), files)
        assertEquals(
            ArkeRejectReason.EMPTY_SELECTION,
            (fileResult as ArkeValidation.Rejected).reason
        )
    }

    @Test
    fun `arke single pick with many selected rejected`() {
        val result = validate(
            listOf("D:/Work/a.txt", "D:/Work/b.txt"), file
        )
        assertEquals(
            ArkeRejectReason.TOO_MANY,
            (result as ArkeValidation.Rejected).reason
        )
    }

    @Test
    fun `displaced picker caller is answered, same pending is not`() {
        val answers = mutableListOf<List<String>>()
        val slot = PickerPendingSlot<List<String>>(emptyList()) {
            answers += it
        }
        val first = Any()
        val second = Any()
        slot.replace(first)
        slot.replace(first) // error retry, same pending
        assertEquals(0, answers.size)
        slot.replace(second) // displaced: answered cancelled
        assertEquals(listOf(emptyList<String>()), answers)
        slot.replace(null)
        assertEquals(2, answers.size)
    }
}
