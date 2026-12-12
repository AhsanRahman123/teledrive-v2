package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Grouped settings-style rows.
 *
 * No enter/exit or corner animation here, deliberately: every row
 * used to run AnimatedVisibility expand/shrink+fade plus two
 * corner springs, so while scrolling Settings the rows clipped,
 * faded and ghosted over each other (2.1.2 field tests, settings
 * and managers alike). A row is either there at full height or
 * not there; scrolling must never animate layout.
 */
@Composable
fun GroupedList(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    content: GroupedListScope.() -> Unit
) {
    val items = GroupedListScope().apply(content).items
    val visible = items.filter { it.visible }
    if (visible.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
    ) {
        visible.forEachIndexed { index, item ->
            Surface(
                shape = groupedShape(
                    isFirst = index == 0,
                    isLast = index == visible.lastIndex
                ),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                item.content()
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

/** Static group corners: outer at the ends, inner between rows. */
fun groupedShape(isFirst: Boolean, isLast: Boolean): Shape =
    RoundedCornerShape(
        topStart = if (isFirst) OUTER_CORNER else INNER_CORNER,
        topEnd = if (isFirst) OUTER_CORNER else INNER_CORNER,
        bottomStart = if (isLast) OUTER_CORNER else INNER_CORNER,
        bottomEnd = if (isLast) OUTER_CORNER else INNER_CORNER
    )

private val OUTER_CORNER = 24.dp
private val INNER_CORNER = 6.dp
