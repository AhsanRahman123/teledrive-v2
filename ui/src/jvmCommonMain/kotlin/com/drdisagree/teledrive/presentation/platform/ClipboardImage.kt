package com.drdisagree.teledrive.presentation.platform

import java.io.File

/**
 * Reads an image off the system clipboard (spec §3.4, paste as a new
 * file): when the clipboard holds an image, it is written as a PNG
 * into [cacheDir] and the file returned; otherwise null. Desktop reads
 * the AWT clipboard; Android returns null (text paste still works
 * there through the Compose clipboard).
 */
expect suspend fun readClipboardImageFile(cacheDir: File): File?
