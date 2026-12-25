package com.drdisagree.teledrive.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_clear_selection

/**
 * Selection cancel (X), two-way door (2.1.17 item 4: "41 selected,
 * X not working"). Deliberately a plain [IconButton]: the previous
 * TooltipBox-wrapped button put a tooltip gesture layer over the
 * one control that must always answer a click, on every surface
 * that carries selection (Files, Gallery, Collection, Trash,
 * Search). The label stays as the content description.
 */
@Composable
fun SelectionCancelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(Res.string.common_clear_selection)
        )
    }
}
