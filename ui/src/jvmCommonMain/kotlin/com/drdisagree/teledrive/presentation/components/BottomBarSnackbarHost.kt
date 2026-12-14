package com.drdisagree.teledrive.presentation.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset

/**
 * The bar is drawn over the screen, so a plain host would sit behind it. The inset animates,
 * because swapping the host would rebuild the snackbar mid-flight.
 *
 * Toasts are small wrap-content pills (2.1.5 share verdict: the
 * default full-width black bar covered the bottom row and read
 * as a second transfer bar beside the widget). Same pill shape
 * the PDF Copied toast already uses.
 */
@Composable
fun BottomBarSnackbarHost(
    hostState: SnackbarHostState,
    applyInset: Boolean = true,
    modifier: Modifier = Modifier
) {
    val target = if (applyInset) LocalBottomBarInset.current else 0.dp
    val inset by animateDpAsState(targetValue = target, label = "snackbarInset")

    SnackbarHost(
        hostState = hostState,
        modifier = Modifier
            .padding(bottom = inset)
            .wrapContentWidth()
            .then(modifier)
    ) { data ->
        Snackbar(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = SNACKBAR_PILL_MAX_WIDTH_DP.dp)
                .wrapContentWidth(),
            shape = RoundedCornerShape(50),
            action = data.visuals.actionLabel?.let { label ->
                {
                    TextButton(onClick = { data.performAction() }) {
                        Text(label)
                    }
                }
            },
            dismissAction = if (data.visuals.withDismissAction) {
                {
                    TextButton(onClick = { data.dismiss() }) {
                        Text("Dismiss")
                    }
                }
            } else {
                null
            }
        ) {
            Text(data.visuals.message)
        }
    }
}

/** Toast pill cap: wraps its text, never spans the window. */
const val SNACKBAR_PILL_MAX_WIDTH_DP = 520
