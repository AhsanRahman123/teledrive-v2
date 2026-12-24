package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferWidgetKind
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import com.drdisagree.teledrive.domain.model.WidgetColourSpec
import com.drdisagree.teledrive.domain.model.WidgetFaceTone
import com.drdisagree.teledrive.domain.model.WidgetPlacement
import com.drdisagree.teledrive.domain.model.decodeEnabledWidgets
import com.drdisagree.teledrive.domain.model.decodeWidgetColours
import com.drdisagree.teledrive.domain.model.decodeWidgetPlacements
import com.drdisagree.teledrive.domain.model.encodeEnabledWidgets
import com.drdisagree.teledrive.domain.model.encodeWidgetColours
import com.drdisagree.teledrive.domain.model.encodeWidgetPlacements
import com.drdisagree.teledrive.domain.model.legacyWidgetColourSpec
import com.drdisagree.teledrive.domain.model.widgetColourFor
import com.drdisagree.teledrive.domain.model.widgetPlacementFor
import com.drdisagree.teledrive.domain.model.withWidgetColour
import com.drdisagree.teledrive.domain.model.withWidgetPlacement
import com.drdisagree.teledrive.presentation.navigation.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Widget family rules (2026-12-24): one/two/all three enabled,
 * per-widget colour/position/hidden, honest counts, Island
 * dot/announce/live/done, never inside a viewer, anchors inside
 * the content rect (sidebar excluded by the host).
 */
class TransferWidgetFamilyTest {

    private fun summary(
        active: Int = 0,
        running: Int = 0,
        paused: Int = 0,
        uploading: Int = 0,
        downloading: Int = 0,
        transferred: Long = 0,
        total: Long = 0,
        speed: Long = 0,
        completed: Int = 0,
        failed: Int = 0,
        stage: String? = null,
        uploadSpeed: Long = 0,
        downloadSpeed: Long = 0
    ) = TransferStripSummary(
        activeCount = active,
        pausedCount = paused,
        runningCount = running,
        uploadingCount = uploading,
        downloadingCount = downloading,
        transferredBytes = transferred,
        totalBytes = total,
        speedBytesPerSecond = speed,
        completedCount = completed,
        failedCount = failed,
        stageLabel = stage,
        uploadSpeedBytesPerSecond = uploadSpeed,
        downloadSpeedBytesPerSecond = downloadSpeed
    )

    @Test
    fun `legacy style migrates and explicit sets round trip`() {
        assertEquals(
            setOf(TransferWidgetKind.CLEAN_CARD),
            decodeEnabledWidgets("", TransferWidgetStyle.STRIP)
        )
        assertEquals(
            setOf(TransferWidgetKind.CAPSULE),
            decodeEnabledWidgets("", TransferWidgetStyle.BUBBLE)
        )
        val all = TransferWidgetKind.entries.toSet()
        assertEquals(
            all,
            decodeEnabledWidgets(encodeEnabledWidgets(all), TransferWidgetStyle.STRIP)
        )
        // Explicit all-off is not the migration state.
        assertEquals(
            emptySet<TransferWidgetKind>(),
            decodeEnabledWidgets(
                encodeEnabledWidgets(emptySet()), TransferWidgetStyle.STRIP
            )
        )
        assertEquals(
            setOf(TransferWidgetKind.ISLAND, TransferWidgetKind.CAPSULE),
            decodeEnabledWidgets("ISLAND,CAPSULE,JUNK", TransferWidgetStyle.STRIP)
        )
    }

    @Test
    fun `sixteen presets in approved order with defaults per widget`() {
        assertEquals(16, WIDGET_PRESET_COLOURS.size)
        assertEquals(
            listOf(
                "Orange", "Amber", "Yellow", "Lime", "Green", "Teal",
                "Cyan", "Blue", "Indigo", "Purple", "Pink", "Red",
                "Brown", "Slate", "Black", "White"
            ),
            WIDGET_PRESET_COLOURS.map { it.name }
        )
        // Colour mock defaults: orange island, blue card, green capsule.
        assertEquals(
            "Orange",
            WIDGET_PRESET_COLOURS[
                widgetColourFor("", TransferWidgetKind.ISLAND).preset
            ].name
        )
        assertEquals(
            "Blue",
            WIDGET_PRESET_COLOURS[
                widgetColourFor("", TransferWidgetKind.CLEAN_CARD).preset
            ].name
        )
        assertEquals(
            "Green",
            WIDGET_PRESET_COLOURS[
                widgetColourFor("", TransferWidgetKind.CAPSULE).preset
            ].name
        )
    }

    @Test
    fun `per widget colour own fade and tone round trip independently`() {
        var encoded = ""
        encoded = withWidgetColour(
            encoded, TransferWidgetKind.ISLAND,
            WidgetColourSpec(
                preset = -1, customArgb = 0xFF123456.toInt(),
                fadeArgb = 0xFFDB2777.toInt(), tone = WidgetFaceTone.DARK
            )
        )
        encoded = withWidgetColour(
            encoded, TransferWidgetKind.CAPSULE,
            WidgetColourSpec(preset = 9, tone = WidgetFaceTone.LIGHT)
        )
        val decoded = decodeWidgetColours(encoded)
        assertEquals(0xFF123456.toInt(), decoded[TransferWidgetKind.ISLAND]?.customArgb)
        assertEquals(0xFFDB2777.toInt(), decoded[TransferWidgetKind.ISLAND]?.fadeArgb)
        assertEquals(WidgetFaceTone.DARK, decoded[TransferWidgetKind.ISLAND]?.tone)
        assertEquals(9, decoded[TransferWidgetKind.CAPSULE]?.preset)
        assertEquals(WidgetFaceTone.LIGHT, decoded[TransferWidgetKind.CAPSULE]?.tone)
        // Untouched widget keeps its default; re-encode is stable.
        assertEquals(
            7, widgetColourFor(encoded, TransferWidgetKind.CLEAN_CARD).preset
        )
        assertEquals(encoded, encodeWidgetColours(decoded))
        // Malformed entries drop, never crash.
        assertTrue(decodeWidgetColours("JUNK;ISLAND=x,y").isEmpty())
        assertEquals(
            15,
            decodeWidgetColours("ISLAND=99,0,0,AUTO")[TransferWidgetKind.ISLAND]?.preset
        )
    }

    @Test
    fun `legacy colour maps onto presets and accent follows default`() {
        assertEquals(7, legacyWidgetColourSpec(1, 0)?.preset)
        assertEquals(4, legacyWidgetColourSpec(2, 0)?.preset)
        assertEquals(1, legacyWidgetColourSpec(3, 0)?.preset)
        assertEquals(9, legacyWidgetColourSpec(4, 0)?.preset)
        assertEquals(11, legacyWidgetColourSpec(5, 0)?.preset)
        assertEquals(5, legacyWidgetColourSpec(6, 0)?.preset)
        assertEquals(
            -1, legacyWidgetColourSpec(-1, 0xFFABCDEF.toInt())?.preset
        )
        assertNull(legacyWidgetColourSpec(0, 0))
        assertNull(legacyWidgetColourSpec(-1, 0))
    }

    @Test
    fun `face tones resolve and same tone accent never vanishes`() {
        val orange = WidgetColourSpec(preset = 0)
        assertFalse(widgetFaceColours(orange, appDarkTheme = false).darkFace)
        assertTrue(widgetFaceColours(orange, appDarkTheme = true).darkFace)
        assertFalse(
            widgetFaceColours(
                orange.copy(tone = WidgetFaceTone.LIGHT), appDarkTheme = true
            ).darkFace
        )
        assertTrue(
            widgetFaceColours(
                orange.copy(tone = WidgetFaceTone.DARK), appDarkTheme = false
            ).darkFace
        )
        // White preset on a light face, black on a dark face.
        val whiteOnLight = widgetFaceColours(
            WidgetColourSpec(preset = 15, tone = WidgetFaceTone.LIGHT),
            appDarkTheme = false
        )
        assertTrue(whiteOnLight.accentArgb != whiteOnLight.faceArgb)
        val blackOnDark = widgetFaceColours(
            WidgetColourSpec(preset = 14, tone = WidgetFaceTone.DARK),
            appDarkTheme = true
        )
        assertTrue(blackOnDark.accentArgb != blackOnDark.faceArgb)
        // Fade second colour passes through.
        val faded = widgetFaceColours(
            WidgetColourSpec(preset = 0, fadeArgb = 0xFFDB2777.toInt()),
            appDarkTheme = false
        )
        assertEquals(0xFFDB2777.toInt(), faded.fadeArgb)
        assertTrue(widgetHasFade(WidgetColourSpec(0, fadeArgb = 1)))
        assertFalse(widgetHasFade(WidgetColourSpec(0)))
    }

    @Test
    fun `placements round trip per widget with hidden and legacy migration`() {
        var encoded = ""
        encoded = withWidgetPlacement(
            encoded, TransferWidgetKind.CAPSULE,
            WidgetPlacement(0.9f, 0.7f, hidden = true)
        )
        encoded = withWidgetPlacement(
            encoded, TransferWidgetKind.ISLAND,
            WidgetPlacement(0.5f, 0.05f)
        )
        val decoded = decodeWidgetPlacements(encoded)
        assertEquals(true, decoded[TransferWidgetKind.CAPSULE]?.hidden)
        assertEquals(0.5f, decoded[TransferWidgetKind.ISLAND]?.centreX)
        assertEquals(encoded, encodeWidgetPlacements(decoded))
        // Legacy anchor + hidden migrate to the legacy kind only.
        val migrated = widgetPlacementFor(
            "", TransferWidgetKind.CLEAN_CARD,
            legacyAnchor = 0.2f to 0.8f, legacyHidden = true,
            legacyKind = TransferWidgetKind.CLEAN_CARD
        )
        assertEquals(0.2f, migrated.centreX)
        assertTrue(migrated.hidden)
        val island = widgetPlacementFor(
            "", TransferWidgetKind.ISLAND,
            legacyAnchor = 0.2f to 0.8f, legacyHidden = true,
            legacyKind = TransferWidgetKind.CLEAN_CARD
        )
        assertEquals(0.5f, island.centreX)
        assertFalse(island.hidden)
        // Hidden tucks to the nearest corner; tap returns to anchor.
        assertEquals(
            1f to 1f, tuckedCorner(WidgetPlacement(0.9f, 0.8f, hidden = true))
        )
        assertEquals(
            0f to 0f, tuckedCorner(WidgetPlacement(0.1f, 0.2f, hidden = true))
        )
        assertTrue(decodeWidgetPlacements("ISLAND=x").isEmpty())
    }

    @Test
    fun `honest counts active is running only`() {
        // 28 in the active section, 3 actually running, 25 waiting.
        val s = summary(active = 28, running = 3, uploading = 3, completed = 128)
        val counts = widgetCounts(s)
        assertEquals(3, counts.active)
        assertEquals(25, counts.waiting)
        assertEquals(128, counts.done)
        assertEquals(
            listOf("3 active", "25 waiting", "128 done"), widgetChips(s)
        )
        // Huge counts stay whole in chips (no truncation by design).
        val huge = summary(active = 7022, running = 6, completed = 7005, failed = 3)
        assertEquals(
            listOf("6 active", "7016 waiting", "7005 done", "3 failed"),
            widgetChips(huge)
        )
        assertTrue(widgetChips(summary()).isEmpty())
    }

    @Test
    fun `headlines name the moment in plain words`() {
        val up = summary(
            active = 12, running = 3, uploading = 3,
            transferred = 68, total = 100, speed = 5_200_000
        )
        assertEquals(WidgetMoment.UPLOADING, widgetMoment(up))
        assertEquals(
            "Uploading",
            widgetHeadline(up, "5.2 MB/s", "about 2 min left").title
        )
        val both = summary(
            active = 5, running = 4, uploading = 2, downloading = 2,
            total = 100, transferred = 64,
            uploadSpeed = 5_200_000, downloadSpeed = 8_100_000
        )
        assertEquals(WidgetMoment.BOTH_WAYS, widgetMoment(both))
        assertEquals(
            "Upload + Download", widgetHeadline(both, null, null).title
        )
        // Queued only: no running task, so no stage word exists.
        val waiting = summary(active = 24, running = 0)
        assertEquals(WidgetMoment.WAITING_QUEUE, widgetMoment(waiting))
        val staged = summary(
            active = 2, running = 2, stage = "Waiting for Telegram…"
        )
        assertEquals(WidgetMoment.WAITING_STAGE, widgetMoment(staged))
        assertEquals(
            "Waiting for Telegram…",
            widgetHeadline(staged, null, null).title
        )
        assertEquals(
            WidgetMoment.PAUSED,
            widgetMoment(summary(paused = 12, total = 100, transferred = 68))
        )
        assertEquals(
            "All done",
            widgetHeadline(summary(completed = 140), null, null).title
        )
        val failed = summary(completed = 137, failed = 3)
        assertEquals(WidgetMoment.FAILED, widgetMoment(failed))
        assertEquals(
            "3 files could not finish",
            widgetHeadline(failed, null, null).title
        )
        assertEquals(WidgetMoment.IDLE, widgetMoment(summary()))
    }

    @Test
    fun `eta is plain words and percent is the true batch`() {
        assertNull(etaPlainWords(null))
        assertEquals("almost done", etaPlainWords(3))
        assertEquals("about 40 sec left", etaPlainWords(40))
        assertEquals("about 2 min left", etaPlainWords(120))
        assertEquals("about 1 h 5 min left", etaPlainWords(3900))
        val s = summary(
            active = 10, running = 2, uploading = 2,
            transferred = 500, total = 1000, speed = 100
        )
        assertEquals(50, s.percent)
        assertEquals(5L, widgetEtaSeconds(s))
        assertNull(widgetEtaSeconds(summary(total = 100, transferred = 10)))
        assertNull(
            widgetEtaSeconds(summary(total = 100, transferred = 100, speed = 5))
        )
    }

    @Test
    fun `island dot announce live done panel`() {
        val idle = summary(completed = 10)
        val live = summary(active = 4, running = 2, uploading = 2)
        assertEquals(
            IslandFace.DOT, islandFace(idle, false, 0, 0, nowMs = 1000)
        )
        assertEquals(
            IslandFace.ANNOUNCE,
            islandFace(live, false, announceUntilMs = 2000, 0, nowMs = 1000)
        )
        assertEquals(
            IslandFace.LIVE,
            islandFace(live, false, announceUntilMs = 500, 0, nowMs = 1000)
        )
        assertEquals(
            IslandFace.DONE,
            islandFace(idle, false, 0, doneUntilMs = 2000, nowMs = 1000)
        )
        // Melted back to the dot after the done window.
        assertEquals(
            IslandFace.DOT,
            islandFace(idle, false, 0, doneUntilMs = 500, nowMs = 1000)
        )
        assertEquals(
            IslandFace.PANEL, islandFace(live, true, 2000, 2000, nowMs = 1000)
        )
        // Paused/failed alone never announces or nags.
        assertEquals(
            IslandFace.DOT,
            islandFace(summary(paused = 3, failed = 2), false, 0, 0, 1000)
        )
        assertTrue(activityStarted(0, 3))
        assertFalse(activityStarted(2, 5))
        assertTrue(activityFinished(3, 0, completedCount = 3))
        assertFalse(activityFinished(3, 0, completedCount = 0))
        assertFalse(activityFinished(0, 0, completedCount = 3))
    }

    @Test
    fun `never inside any viewer and gate decides the family`() {
        val shell = listOf(
            Route.Home, Route.Files(), Route.Trash, Route.Channels,
            Route.Settings, Route.SettingsSection("appearance"),
            Route.Collection("FAVORITES"), Route.Search(),
            Route.DuplicateManager(), Route.EmptyItems(),
            Route.Exclusions, Route.Proxy
        )
        for (route in shell) {
            assertTrue(
                transferWidgetVisible(
                    route, enabled = true, miniPlayerActive = false,
                    fullscreen = false, preferencesLoaded = true,
                    viewerOpen = false
                )
            )
            // The viewer-open signal closes the gate everywhere.
            assertFalse(
                transferWidgetVisible(
                    route, enabled = true, miniPlayerActive = false,
                    fullscreen = false, preferencesLoaded = true,
                    viewerOpen = true
                )
            )
        }
        // Every viewer lives under Preview; Gallery/NoteEditor too.
        for (route in listOf<Route?>(
            Route.Preview("video"), Route.Preview("photo"),
            Route.Preview("doc.pdf"), Route.Preview("page.html"),
            Route.Preview("notes.txt"), Route.Preview("pack.zip"),
            Route.Gallery, Route.GalleryAlbum(null, "Album"),
            Route.NoteEditor(), Route.Transfers, Route.Onboarding, null
        )) {
            assertFalse(
                transferWidgetVisible(
                    route, enabled = true, miniPlayerActive = false,
                    fullscreen = false, preferencesLoaded = true
                )
            )
        }
        assertFalse(
            transferWidgetVisible(
                Route.Files(), enabled = true, miniPlayerActive = true,
                fullscreen = false, preferencesLoaded = true
            )
        )
        assertFalse(
            transferWidgetVisible(
                Route.Files(), enabled = true, miniPlayerActive = false,
                fullscreen = true, preferencesLoaded = true
            )
        )
        assertFalse(
            transferWidgetVisible(
                Route.Files(), enabled = false, miniPlayerActive = false,
                fullscreen = false, preferencesLoaded = true
            )
        )
        assertFalse(
            transferWidgetVisible(
                Route.Files(), enabled = true, miniPlayerActive = false,
                fullscreen = false, preferencesLoaded = false
            )
        )
        val all = TransferWidgetKind.entries.toSet()
        assertEquals(all, visibleWidgetKinds(gateOpen = true, enabled = all))
        assertTrue(visibleWidgetKinds(gateOpen = false, enabled = all).isEmpty())
    }

    @Test
    fun `anchors clamp inside the content rect sidebar excluded`() {
        // Content rect is what the host hands the family: window
        // 1920 minus 232 sidebar = 1688 wide. A left-edge snap
        // rests at the content margin, never over the sidebar.
        val contentW = 1688f
        val contentH = 1000f
        val margin = 12f
        val cardW = 520f
        val cardH = 150f
        val snappedLeft = snapWidgetOffsetToNearestEdge(
            0f, 500f, cardW, cardH, contentW, contentH, margin
        )
        assertEquals(margin, snappedLeft.first)
        val snappedRight = snapWidgetOffsetToNearestEdge(
            contentW, 500f, cardW, cardH, contentW, contentH, margin
        )
        assertEquals(contentW - cardW - margin, snappedRight.first)
        // Centre anchor at the extremes still clamps fully inside.
        assertEquals(
            margin, widgetOffsetForCentre(0f, contentW, cardW, margin)
        )
        assertEquals(
            contentW - cardW - margin,
            widgetOffsetForCentre(1f, contentW, cardW, margin)
        )
        // Narrow content (480 window, collapsed sidebar): panel
        // and card widths fit with margins, words stay inside.
        assertTrue(widgetPanelWidthDp(416f) <= 416f - 24f)
        assertTrue(cleanCardWidthDp(416f) <= 416f - 24f)
        assertTrue(pillWidthDp(416f) <= 416f - 24f)
        assertEquals(480f, widgetPanelWidthDp(1688f))
        assertEquals(520f, cleanCardWidthDp(1688f))
    }

    @Test
    fun `words appear only when the shape has settled`() {
        assertEquals(0f, settledTextAlpha(0f))
        assertEquals(0f, settledTextAlpha(0.5f))
        assertTrue(settledTextAlpha(0.8f) in 0f..1f)
        assertEquals(1f, settledTextAlpha(1f))
        assertEquals(1f, settledTextAlpha(2f))
    }
}
