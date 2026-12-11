package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The restored old-player layout (2.1.1, Pranto's order: ditch the
 * CloudStream overlay face, bring back the previous player).
 *
 * The native libmpv canvas owns the stage between solid control
 * decks. Nothing Compose-drawn ever sits over the native surface,
 * so controls cannot be buried under it (the 2.0 failure) and no
 * second heavyweight window exists to trap fullscreen, fight the
 * OS for z-order, or burn CPU repainting software-alpha zones
 * (the 2.1.0 failure). One window, one focus chain, hardware
 * rendering for the whole face.
 *
 * Decks collapse when the controls auto-hide (H / left-click /
 * stillness), giving the stage the full window; a slim strip with
 * the show-controls button always remains, so the way back is
 * visible. Side previous/next columns flank the stage and survive
 * hiding, dimmed, like the old app.
 */
@Composable
internal fun VideoDeckLayout(
    controlsVisible: Boolean,
    topDeck: @Composable () -> Unit,
    stage: @Composable () -> Unit,
    bottomDeck: @Composable () -> Unit,
    notice: (@Composable () -> Unit)? = null,
    card: (@Composable () -> Unit)? = null,
    sideStart: (@Composable () -> Unit)? = null,
    sideEnd: (@Composable () -> Unit)? = null,
    hiddenStrip: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().background(Color.Black)
    ) {
        if (controlsVisible) {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(DeckBackground)
            ) {
                topDeck()
            }
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (sideStart != null) {
                Box(
                    modifier = Modifier.width(52.dp).fillMaxHeight()
                        .background(Color.Black)
                ) {
                    sideStart()
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                stage()
            }
            if (sideEnd != null) {
                Box(
                    modifier = Modifier.width(52.dp).fillMaxHeight()
                        .background(Color.Black)
                ) {
                    sideEnd()
                }
            }
        }
        if (notice != null) {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(DeckBackground)
            ) {
                notice()
            }
        }
        if (controlsVisible && card != null) {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(DeckBackground)
            ) {
                card()
            }
        }
        if (controlsVisible) {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(DeckBackground)
            ) {
                bottomDeck()
            }
        } else if (hiddenStrip != null) {
            Box(
                modifier = Modifier.fillMaxWidth().height(40.dp)
                    .background(DeckBackground)
            ) {
                hiddenStrip()
            }
        }
    }
}

/** Solid deck colour — no translucency over video anywhere. */
internal val DeckBackground = Color(0xFF14161A)
internal val DeckBorder = Color(0xFF2A2E36)
internal val DeckButtonBackground = Color(0xFF1E2128)
