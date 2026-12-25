package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.drdisagree.teledrive.domain.repository.TransferRepository
import org.koin.compose.koinInject

/**
 * Widget session state that must survive suppression.
 * The overlay host does not compose the widget faces while
 * a viewer/player/gallery/route suppression holds, so the
 * batch-session honesty baseline lives in this holder ABOVE
 * the host; a non-visual observer keeps it fed while
 * suppressed, and the faces only paint. A batch finishing
 * inside a viewer therefore still shows its done tick/count
 * when the widget returns.
 */
class TransferWidgetSessionState {
    val honesty = TransferSessionHonesty()

    var data by mutableStateOf<TransferWidgetData?>(null)
        private set

    /**
     * Shared centre anchor + prefs-echo bookkeeping, held
     * ABOVE the overlay host (fix round 2026-12-25): when
     * this was `remember` inside TransferWidget, viewer
     * suppression disposed it and the widget reseeded (and
     * could jump) on return. Null anchor = not seeded yet.
     */
    var anchor by mutableStateOf<Pair<Float, Float>?>(null)
    var lastPersistedAnchor by mutableStateOf<String?>(null)
    var userMovedAnchor by mutableStateOf(false)

    /**
     * Feed the session; true when the paint actually changed.
     * The 1 s clock tick re-emits an equal summary while
     * idle — observing it again is a no-op, so the faces
     * never recompose/repaint on a timer alone (2.1.24
     * flicker). A changed summary still lands at once.
     */
    fun observe(next: TransferWidgetData): Boolean {
        if (data == next) return false
        data = next
        return true
    }
}

@Composable
internal fun rememberTransferWidgetSession():
    TransferWidgetSessionState = remember {
    TransferWidgetSessionState()
}

/**
 * Non-visual session observer: collects the one snapshot
 * and feeds the session holder whether or not the faces
 * are suppressed. It paints nothing, takes no input and
 * exposes no semantics, so composing it above the overlay
 * host never puts a widget over a viewer.
 */
@Composable
internal fun TransferWidgetSessionObserver(
    session: TransferWidgetSessionState,
    suppressed: Boolean,
    transferRepository: TransferRepository = koinInject()
) {
    val data = rememberTransferWidgetData(
        transferRepository, session.honesty,
        initialData = session.data
    )
    LaunchedEffect(data, suppressed) {
        session.observe(data)
    }
}
