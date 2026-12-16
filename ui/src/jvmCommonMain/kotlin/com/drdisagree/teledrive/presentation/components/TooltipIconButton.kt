package com.drdisagree.teledrive.presentation.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Adds a plain tooltip to an existing icon-only action without changing its click target,
 * enabled state, keyboard behavior, or semantics. Opens Below: most
 * toolbars sit at the window top, where an Above tooltip clipped
 * off-screen and ~11 icons read as unlabelled (2.1.7).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TooltipAnchor(
    tooltip: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val label = tooltip?.takeIf { it.isNotBlank() }
    if (label == null) {
        content()
    } else {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                positioning = TooltipAnchorPosition.Below
            ),
            tooltip = { PlainTooltip { Text(label) } },
            state = rememberTooltipState(),
            modifier = modifier
        ) {
            content()
        }
    }
}

@Composable
fun TooltipIconButton(
    tooltip: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    TooltipAnchor(tooltip = tooltip, modifier = modifier) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            content = content
        )
    }
}
