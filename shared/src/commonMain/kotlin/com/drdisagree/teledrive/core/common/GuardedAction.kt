package com.drdisagree.teledrive.core.common

import kotlinx.coroutines.CancellationException

/**
 * vc253 guarded trash: a trash action that throws must surface as a
 * failure message, never kill the launch or leave a working indicator
 * stuck. Cancellation is the caller's word and always propagates.
 * Returns the block's result, or null after [onFailure].
 */
suspend fun <T> runGuarded(
    onFailure: (Throwable) -> Unit,
    block: suspend () -> T
): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    SafeLog.w("GuardedAction", "Guarded action failed", failure)
    onFailure(failure)
    null
}
