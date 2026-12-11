package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.data.local.entity.TransferEntity

/**
 * The seam the queue drainer runs one claimed transfer through.
 * [TransferExecutor] is the production implementation; tests drive the
 * drainer with scripted outcomes so pause/resume races can be replayed
 * deterministically instead of depending on TDLib timing.
 */
fun interface TransferRunner {
    suspend fun execute(transfer: TransferEntity): TransferOutcome
}
