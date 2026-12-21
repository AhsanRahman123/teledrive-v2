package com.drdisagree.teledrive.desktop.ui

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Live detection for the picker-choice setting: RustyFiles
 * install + Open/Save dialog replacement state (HKCU CLSID
 * overrides -> existing DLL), and arke.exe location (Folder
 * verb, uninstall entries, known paths). Read-only registry
 * and file checks; decisions stay in DesktopPickerChoice.kt.
 * Off Windows everything reports not installed, so picking
 * falls back to our picker with a notice, never blocks.
 */
internal object DesktopPickerDetection {

    private val isWindows: Boolean
        get() = System.getProperty("os.name")
            ?.contains("win", ignoreCase = true) == true

    // Windows file-dialog COM classes RustyFiles overrides.
    private val dialogClsids = listOf(
        "{DC1C5A9C-E88A-4dde-A5A1-60F82A20AEF7}", // FileOpenDialog
        "{C0B4E2F3-BA21-4773-8DBA-335EC946EB8B}" // FileSaveDialog
    )

    fun rustyFilesState(): RustyFilesState {
        if (!isWindows) return RustyFilesState.NOT_INSTALLED
        val dlls = dialogClsids.map { clsid ->
            registryString(
                WinReg.HKEY_CURRENT_USER,
                "Software\\Classes\\CLSID\\$clsid\\InprocServer32",
                ""
            )?.let(::expandEnvVars)
        }
        return rustyFilesState(
            overrideDllPaths = dlls,
            dllExists = { File(it).isFile },
            installed = rustyFilesExe() != null
        )
    }

    fun rustyFilesExe(): String? {
        if (!isWindows) return null
        val candidates = mutableListOf<String?>()
        candidates += envPath("LOCALAPPDATA", "rustyfiles\\current\\rustyfiles.exe")
        candidates += envPath("USERPROFILE", "scoop\\apps\\rustyfiles\\current\\rustyfiles.exe")
        candidates += envPath("ProgramFiles", "RustyFiles\\rustyfiles.exe")
        candidates += uninstallExe("rustyfiles")
        return firstExistingPath(candidates) { File(it).isFile }
    }

    fun arkeState(): ArkeState = ArkeState(arkeExe())

    fun arkeExe(): String? {
        if (!isWindows) return null
        val candidates = mutableListOf<String?>()
        // Folder verb: only when it actually points at Arke
        // (Explorer or RustyFiles may own it instead).
        for (root in listOf(
            WinReg.HKEY_CURRENT_USER,
            WinReg.HKEY_LOCAL_MACHINE
        )) {
            val command = registryString(
                root,
                "Software\\Classes\\Folder\\shell\\open\\command",
                ""
            )
            val exe = exePathFromCommand(command)
            if (exe != null &&
                exe.contains("arke", ignoreCase = true)
            ) {
                candidates += expandEnvVars(exe)
            }
        }
        candidates += uninstallExe("arke")
        candidates += envPath("LOCALAPPDATA", "Arke\\arke.exe")
        candidates += envPath("LOCALAPPDATA", "Programs\\Arke\\arke.exe")
        candidates += envPath("ProgramFiles", "Arke\\arke.exe")
        candidates += envPath("USERPROFILE", "scoop\\apps\\arke\\current\\arke.exe")
        candidates += envPath("USERPROFILE", "scoop\\shims\\arke.exe")
        return firstExistingPath(candidates) { File(it).isFile }
    }

    /**
     * Exe from an uninstall entry whose DisplayName/key
     * mentions [nameContains]: InstallLocation + known exe
     * names, or DisplayIcon's exe path.
     */
    private fun uninstallExe(nameContains: String): String? {
        val roots = listOf(
            WinReg.HKEY_CURRENT_USER,
            WinReg.HKEY_LOCAL_MACHINE
        )
        val uninstallKeys = listOf(
            "Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
            "Software\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall"
        )
        for (root in roots) {
            for (base in uninstallKeys) {
                val subKeys = runCatching {
                    Advapi32Util.registryGetKeys(root, base)
                }.getOrNull().orEmpty()
                for (sub in subKeys) {
                    val key = "$base\\$sub"
                    val displayName = registryString(root, key, "DisplayName")
                    if (!sub.contains(nameContains, ignoreCase = true) &&
                        displayName?.contains(nameContains, ignoreCase = true) != true
                    ) {
                        continue
                    }
                    val iconExe = exePathFromCommand(
                        registryString(root, key, "DisplayIcon")
                    )
                    if (iconExe != null && File(iconExe).isFile) {
                        return iconExe
                    }
                    val location = registryString(root, key, "InstallLocation")
                    if (location != null) {
                        val found = firstExistingPath(
                            listOf(
                                File(location, "arke.exe").path,
                                File(location, "rustyfiles.exe").path,
                                File(location, "current\\arke.exe").path,
                                File(location, "current\\rustyfiles.exe").path
                            )
                        ) { File(it).isFile }
                        if (found != null) return found
                    }
                }
            }
        }
        return null
    }

    private fun registryString(
        root: WinReg.HKEY,
        key: String,
        value: String
    ): String? = runCatching {
        Advapi32Util.registryGetStringValue(root, key, value)
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun envPath(env: String, child: String): String? =
        System.getenv(env)?.let { File(it, child).path }

    private fun expandEnvVars(path: String): String {
        var result = path.trim().trim('"')
        val pattern = Regex("%([^%]+)%")
        result = pattern.replace(result) { match ->
            System.getenv(match.groupValues[1]) ?: match.value
        }
        return result
    }
}

/**
 * Arke Integration API client (JSON v1 over
 * `arke.exe --api -`, request on stdin so no quoting traps).
 * `open` shows a folder and brings Arke to front; `state`
 * reads the active pane's selection for the confirm bar.
 */
internal object ArkeApiClient {

    fun openFolder(exePath: String, folder: File): Boolean {
        val request = buildJsonObject {
            put("v", 1)
            put("cmd", "open")
            put("path", folder.absolutePath)
        }
        val reply = runApi(exePath, request) ?: return false
        return !reply.contains("\"error\"")
    }

    fun state(exePath: String): ArkeSelection? {
        val request = buildJsonObject {
            put("v", 1)
            put("cmd", "state")
        }
        val reply = runApi(exePath, request) ?: return null
        return parseArkeState(reply)
    }

    private fun runApi(exePath: String, request: JsonObject): String? =
        runCatching {
            val process = ProcessBuilder(exePath, "--api", "-")
                .redirectErrorStream(false)
                .start()
            // Drain stdout AND stderr concurrently (G4): a
            // large state reply filled the pipe while we waited
            // in waitFor, Arke blocked writing, and a healthy
            // Arke timed out as "unavailable".
            val stdout = StringBuilder()
            val drainOut = Thread {
                runCatching {
                    process.inputStream.bufferedReader(Charsets.UTF_8)
                        .forEachLine { synchronized(stdout) {
                            stdout.appendLine(it)
                        } }
                }
            }.apply { isDaemon = true; start() }
            val drainErr = Thread {
                runCatching {
                    process.errorStream.bufferedReader(Charsets.UTF_8)
                        .forEachLine { }
                }
            }.apply { isDaemon = true; start() }
            process.outputStream.bufferedWriter(Charsets.UTF_8).use {
                it.write(request.toString())
            }
            val finished = process.waitFor(10, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching null
            }
            drainOut.join(2_000)
            drainErr.join(500)
            synchronized(stdout) { stdout.toString() }
                .trim()
                .takeIf { it.isNotEmpty() }
        }.getOrNull()
}
