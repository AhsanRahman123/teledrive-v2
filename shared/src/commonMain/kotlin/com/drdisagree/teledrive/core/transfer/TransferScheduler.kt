package com.drdisagree.teledrive.core.transfer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface TransferScheduler {

    fun kick(allowMetered: Boolean)

    fun rekick(allowMetered: Boolean)

    /**
     * True while an in-process drain is writing. The WAL idle tick
     * gates its TRUNCATE on this. Schedulers whose work runs
     * elsewhere (Android WorkManager) keep the shared false flow.
     */
    val draining: StateFlow<Boolean>
        get() = idleDraining

    /**
     * Shutdown: refuse new kicks, cancel the in-process drain and
     * await it up to [timeoutMs]. True when no writer remains.
     * WorkManager-backed schedulers keep this default: their work
     * survives process exit and rows recover on next start.
     */
    suspend fun stopAndAwait(timeoutMs: Long): Boolean = true

    companion object {
        private val idleDraining: StateFlow<Boolean> =
            MutableStateFlow(false).asStateFlow()
    }
}
