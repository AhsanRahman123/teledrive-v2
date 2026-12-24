package com.drdisagree.teledrive.core.files

import java.io.File

interface AppStoragePaths {

    val filesDir: File

    val cacheDir: File

    val externalCacheDir: File?

    val externalStorageRoot: File?

    /** pc2116 storage: whole app data root for the reconciling total. */
    val dataDir: File
        get() = filesDir.parentFile ?: filesDir
}
