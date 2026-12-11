package com.drdisagree.teledrive.presentation.common

import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems

/** So an empty state never flashes before the first rows arrive. */
val LazyPagingItems<*>.isInitialLoad: Boolean
    get() = itemCount == 0 && loadState.refresh is LoadState.Loading

/**
 * Item count for readers outside the lazy list (the shell status
 * bar), subscribed to page arrivals: reading [LazyPagingItems.itemCount]
 * is the invalidation signal the lazy list itself relies on
 * (`items(count = itemCount)` must recompose when a page lands),
 * so a snapshotFlow or composition scope reading it re-runs on
 * presentation. The previous version read only loadState and the
 * snapshot list — neither is guaranteed to change when items are
 * presented (a static PagingData presents with loadState already
 * NotLoading), so the publisher never re-fired and the status bar
 * stayed at the pre-paging count over a populated place
 * (ShellLayoutRenderTest stuck below "2 items" through two fixes).
 * loadState and the snapshot list are read too, and the larger of
 * itemCount / snapshot size wins, so whichever signal a paging
 * version backs, the count republishes and never under-reports.
 */
val LazyPagingItems<*>.observedItemCount: Int
    get() {
        val presented = itemCount
        val snapshot = itemSnapshotList.size
        @Suppress("UNUSED_EXPRESSION") // the loadState read is a subscription
        loadState
        return maxOf(presented, snapshot)
    }
