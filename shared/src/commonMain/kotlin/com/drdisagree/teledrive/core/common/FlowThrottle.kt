package com.drdisagree.teledrive.core.common

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * First value at once, then at most one value per [periodMs], always
 * the latest. Bounds how often a downstream collector (and, for a Room
 * flow, its re-query on invalidation) runs during a write burst —
 * sync inserting in batches, a folder of uploads landing — while the
 * numbers still climb live and the final value is never dropped.
 * Unlike debounce, the first value is not held back: paint is never
 * gated on the throttle.
 */
fun <T> Flow<T>.throttleLatest(periodMs: Long): Flow<T> = flow {
    coroutineScope {
        val latest = Channel<T>(Channel.CONFLATED)
        launch {
            try {
                collect { latest.trySend(it) }
            } finally {
                latest.close()
            }
        }
        for (value in latest) {
            emit(value)
            delay(periodMs)
        }
    }
}
