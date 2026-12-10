package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.runtime.Composable
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsKindKey
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceIds
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.player_kind_instrumental
import com.drdisagree.teledrive.desktop.resources.player_kind_not_found
import com.drdisagree.teledrive.desktop.resources.player_kind_plain
import com.drdisagree.teledrive.desktop.resources.player_kind_synced
import com.drdisagree.teledrive.desktop.resources.player_kind_word
import com.drdisagree.teledrive.desktop.resources.player_source_own
import org.jetbrains.compose.resources.stringResource

/**
 * Display text for the data-layer lyrics labels (Phase 9 localisation):
 * the audio package deals in keys and ids; the words live here, in the
 * desktop resources, like every other player string.
 */
@Composable
fun lyricsKindText(key: LyricsKindKey): String = stringResource(
    when (key) {
        LyricsKindKey.NOT_FOUND -> Res.string.player_kind_not_found
        LyricsKindKey.INSTRUMENTAL -> Res.string.player_kind_instrumental
        LyricsKindKey.WORD_BY_WORD -> Res.string.player_kind_word
        LyricsKindKey.SYNCED -> Res.string.player_kind_synced
        LyricsKindKey.PLAIN_TEXT -> Res.string.player_kind_plain
    }
)

/** A lyrics source's display name: the user's own lyrics are a phrase; the rest are service names. */
@Composable
fun lyricsSourceText(sourceId: String): String =
    if (sourceId == LyricsSourceIds.LOCAL) {
        stringResource(Res.string.player_source_own)
    } else {
        LyricsSourceIds.label(sourceId)
    }
