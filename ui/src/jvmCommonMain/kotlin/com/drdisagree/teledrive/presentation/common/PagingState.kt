package com.drdisagree.teledrive.presentation.common

import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems

/** So an empty state never flashes before the first rows arrive. */
val LazyPagingItems<*>.isInitialLoad: Boolean
    get() = itemCount == 0 && loadState.refresh is LoadState.Loading

/**
 * Item count for readers outside the lazy list (the shell status
 * bar): [LazyPagingItems.itemCount] is a plain differ field, not
 * snapshot state, so reading it alone never recomposes when pages
 * land — a count published from it stays at whatever it was before
 * the first page arrived (folders only, over a populated place)
 * until some unrelated state change recomposes the screen. The
 * snapshot list and load state are snapshot-backed and update when
 * pages are presented, so reading them inside PublishShellStatus's
 * snapshotFlow subscribes the publisher to page arrivals and the
 * count stays truthful even when the publishing scope itself does
 * not recompose.
 */
@Suppress("UNUSED_EXPRESSION") // the loadState read is the subscription
val LazyPagingItems<*>.observedItemCount: Int
    get() {
        loadState
        return itemSnapshotList.size
    }
