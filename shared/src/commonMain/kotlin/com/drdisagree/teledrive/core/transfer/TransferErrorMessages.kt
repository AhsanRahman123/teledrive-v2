package com.drdisagree.teledrive.core.transfer

interface TransferErrorMessages {

    val keyMissing: String

    val noFileReference: String

    val fileRecordMissing: String

    val noLocalCopy: String

    val localFileGone: String

    val uploadEnded: String

    val uploadStalled: String

    val downloadEnded: String

    val downloadStalled: String

    val downloadedMissing: String

    val noRemoteCopy: String

    val decryptionFailed: String

    val saveFailed: String

    val verifyFailed: String

    fun destinationFull(neededBytes: Long): String

    fun cacheFull(neededBytes: Long): String

    /** Why a transfer is waiting, and when it tries again on its own. */
    fun retrying(reason: String, attempt: Int, maxRetries: Int, seconds: Long): String =
        "$reason — retry $attempt of $maxRetries in $seconds s"
}
