package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollbarAdapter
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun DesktopVerticalScrollbar(
    state: ScrollableState,
    modifier: Modifier
) {
    // Wide, always-visible thumb (2.1.11): the default thin
    // bar was unusable on a 2,295-row queue. 12dp thick with a
    // 48dp minimum thumb, draggable, theme colours.
    val thumb = MaterialTheme.colorScheme.onSurfaceVariant
    VerticalScrollbar(
        adapter = remember(state) { ScrollableStateScrollbarAdapter(state) },
        modifier = modifier,
        style = ScrollbarStyle(
            hoverDurationMillis = 300,
            thickness = 12.dp,
            minimalHeight = 48.dp,
            hoverColor = thumb.copy(alpha = 0.9f),
            unhoverColor = thumb.copy(alpha = 0.55f),
            shape = RoundedCornerShape(6.dp)
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun DesktopHorizontalScrollbar(
    state: ScrollableState,
    modifier: Modifier
) {
    val thumb = MaterialTheme.colorScheme.onSurfaceVariant
    HorizontalScrollbar(
        adapter = remember(state) { ScrollableStateScrollbarAdapter(state) },
        modifier = modifier,
        style = ScrollbarStyle(
            hoverDurationMillis = 300,
            thickness = 12.dp,
            minimalHeight = 48.dp,
            hoverColor = thumb.copy(alpha = 0.9f),
            unhoverColor = thumb.copy(alpha = 0.55f),
            shape = RoundedCornerShape(6.dp)
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
private class ScrollableStateScrollbarAdapter(
    private val state: ScrollableState
) : ScrollbarAdapter {

    override val scrollOffset: Float
        get() = state.scrollIndicatorState?.scrollOffset?.toFloat() ?: 0f

    override fun maxScrollOffset(containerSize: Int): Float {
        val indicator = state.scrollIndicatorState ?: return 0f
        return (indicator.contentSize - indicator.viewportSize)
            .coerceAtLeast(0)
            .toFloat()
    }

    override suspend fun scrollTo(containerSize: Int, scrollOffset: Float) {
        val indicator = state.scrollIndicatorState ?: return
        val maximum = (indicator.contentSize - indicator.viewportSize)
            .coerceAtLeast(0)
            .toFloat()
        val target = scrollOffset.coerceIn(0f, maximum)
        val delta = target - indicator.scrollOffset
        if (delta != 0f) {
            state.scroll {
                scrollBy(delta)
            }
        }
    }
}
