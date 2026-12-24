package com.drdisagree.teledrive.core.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * Coalescing upstream of SQL (WAL fix, 2026-12-24): first value
 * immediately, then [query] re-runs only after the cheap
 * [invalidation] trigger goes quiet for [quietMs]. The trigger
 * absorbs every write in a burst; the expensive aggregate runs once
 * per burst instead of once per write, so readers stop re-pinning
 * WAL snapshots and checkpoints get gaps to complete in. A throttle
 * downstream of a Room flow cannot do this: Room has already
 * re-queried by the time the throttle drops the emission
 * (measured: ~3x re-query, WAL peak 28-74 MB vs 4.89 MB control).
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> coalescedQuery(
    invalidation: Flow<*>,
    quietMs: Long,
    query: suspend () -> T
): Flow<T> = flow {
    emit(query())
    emitAll(
        invalidation.drop(1)
            .debounce(quietMs)
            .map { query() }
    )
}.distinctUntilChanged()
