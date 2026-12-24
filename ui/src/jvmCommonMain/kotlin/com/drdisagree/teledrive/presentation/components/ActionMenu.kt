package com.drdisagree.teledrive.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * Callers leave out actions that do not apply, so the menu stays as short as the selection allows.
 */
@Composable
fun ActionMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    actions: List<MenuAction>,
    modifier: Modifier = Modifier
) {
    val stack = remember { mutableStateListOf<MenuAction>() }

    // Reset after the dismiss animation, so the menu does not visibly rewind.
    LaunchedEffect(expanded) {
        if (!expanded) {
            delay(RESET_DELAY_MS.milliseconds)
            stack.clear()
        }
    }

    val parent = stack.lastOrNull()

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = EDGE_INSET,
        modifier = modifier.widthIn(min = 220.dp, max = 340.dp)
            .heightIn(max = dialogListMaxHeight(fraction = 0.72f, max = 720.dp))
    ) {
        if (parent != null) {
            CompactMenuItem(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                text = {
                    Text(
                        text = parent.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                onClick = { stack.removeAt(stack.lastIndex) }
            )
            HorizontalDivider()
        }
        (parent?.children ?: actions).forEach { action ->
            CompactMenuItem(
                icon = action.icon,
                text = {
                    Text(
                        action.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = if (action.children.isEmpty()) {
                    null
                } else {
                    {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(CHEVRON_SIZE)
                        )
                    }
                },
                onClick = {
                    if (action.children.isEmpty()) {
                        action.onClick()
                        onDismissRequest()
                    } else {
                        stack.add(action)
                    }
                }
            )
        }
    }
}

// Pulls the popup inward from the top bar edge; DropdownMenu mirrors it for RTL, so do not negate
// it.
private val EDGE_INSET = DpOffset(x = (-8).dp, y = 0.dp)
private val ICON_SIZE = 20.dp
private val CHEVRON_SIZE = 18.dp
private const val RESET_DELAY_MS = 200L

/**
 * One compact overflow-menu row, everywhere (2.1.6 verdict: tall
 * plain lists, huge row spacing, no icons, lower items unreachable).
 * Icon slot always reserved so labels align whether or not an icon
 * exists; tight padding; single line.
 */
@Composable
fun CompactMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    DropdownMenuItem(
        text = text,
        onClick = onClick,
        modifier = modifier.heightIn(min = 40.dp),
        enabled = enabled,
        leadingIcon = {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(ICON_SIZE)
                )
            } else {
                Spacer(Modifier.size(ICON_SIZE))
            }
        },
        trailingIcon = trailingIcon,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
    )
}
