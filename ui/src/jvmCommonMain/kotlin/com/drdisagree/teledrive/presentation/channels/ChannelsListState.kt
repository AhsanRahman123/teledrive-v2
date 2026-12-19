package com.drdisagree.teledrive.presentation.channels

import com.drdisagree.teledrive.domain.model.DriveChannel

/**
 * Empty is not loading (D15): before the first channel emission the
 * screen says it is looking; "No drives yet" is only for a loaded,
 * truly empty account. The old screen read the initial empty list as
 * the empty state and flashed it on every open.
 */
enum class ChannelsListState { LOADING, EMPTY, LIST }

fun channelsListState(loaded: Boolean, channels: List<DriveChannel>): ChannelsListState =
    when {
        !loaded -> ChannelsListState.LOADING
        channels.isEmpty() -> ChannelsListState.EMPTY
        else -> ChannelsListState.LIST
    }
