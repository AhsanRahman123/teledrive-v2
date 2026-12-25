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
        downloadSpeed: Long = 0,
        moving: Int? = null,
        preparing: Int = 0,
        enqueueing: Int = 0,
        movingUploading: Int? = null,
        movingDownloading: Int? = null,
        stalled: Int = 0
    ): TransferStripSummary {
        val movingTotal = moving ?: (running - preparing - stalled)
            .coerceAtLeast(0)
        val movingUp = movingUploading
            ?: minOf(uploading, movingTotal)
        val movingDown = movingDownloading
            ?: minOf(downloading, (movingTotal - movingUp)
                .coerceAtLeast(0))
        return TransferStripSummary(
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
        movingCount = movingTotal,
        movingUploadingCount = movingUp,
        movingDownloadingCount = movingDown,
        preparingCount = preparing,
        stalledCount = stalled,
        uploadSpeedBytesPerSecond = uploadSpeed,
        downloadSpeedBytesPerSecond = downloadSpeed,
        enqueueingCount = enqueueing
        )
    }

    @Test
    fun `off by default and explicit sets round trip`() {
        // 2.1.18: blank = not opted in = none, either legacy style.
        assertEquals(
            emptySet<TransferWidgetKind>(),
            decodeEnabledWidgets("", TransferWidgetStyle.STRIP)
        )
        assertEquals(
            emptySet<TransferWidgetKind>(),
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
            active = 2, running = 2, uploading = 2, preparing = 2,
            stage = "Waiting for Telegram…"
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
        // Round coordinator widths (vc263 parity): card 340, pill 300.
        assertEquals(340f, cleanCardWidthDp(1688f))
        assertEquals(300f, pillWidthDp(1688f))
    }

    @Test
    fun `q4 all presets pass contrast in both themes`() {
        for (preset in 0..15) {
            for (dark in listOf(false, true)) {
                for (tone in WidgetFaceTone.entries) {
                    val c = widgetFaceColours(
                        WidgetColourSpec(preset = preset, tone = tone),
                        appDarkTheme = dark
                    )
                    val where = "preset=$preset dark=$dark tone=$tone"
                    assertTrue(
                        "$where text ${argbContrast(c.textArgb, c.faceArgb)}",
                        argbContrast(c.textArgb, c.faceArgb) >= 4.5
                    )
                    assertTrue(
                        "$where muted",
                        argbContrast(c.mutedArgb, c.faceArgb) >= 4.5
                    )
                    assertTrue(
                        "$where done chip " + argbContrast(
                            c.doneChipTextArgb,
                            c.doneChipBackgroundArgb
                        ),
                        argbContrast(
                            c.doneChipTextArgb,
                            c.doneChipBackgroundArgb
                        ) >= 4.5
                    )
                    assertTrue(
                        "$where failed chip",
                        argbContrast(
                            c.failedChipTextArgb,
                            c.failedChipBackgroundArgb
                        ) >= 4.5
                    )
                    assertTrue(
                        "$where accentText " +
                            argbContrast(c.accentTextArgb, c.faceArgb),
                        argbContrast(c.accentTextArgb, c.faceArgb) >= 4.5
                    )
                    assertTrue(
                        "$where accentGraphic",
                        argbContrast(c.accentGraphicArgb, c.faceArgb) >= 3.0
                    )
                    assertTrue(
                        "$where fadeGraphic",
                        argbContrast(c.fadeGraphicArgb, c.faceArgb) >= 3.0
                    )
                    // Words on the filled accent, scrim applied.
                    val scrim = if (
                        c.onAccentArgb == 0xFFFFFFFF.toInt()
                    ) {
                        0xFF000000.toInt()
                    } else {
                        0xFFFFFFFF.toInt()
                    }
                    fun blended(argb: Int): Int {
                        fun mix(shift: Int): Int {
                            val a = (argb shr shift) and 0xFF
                            val b = (scrim shr shift) and 0xFF
                            return (a + (b - a) * c.accentScrimAlpha)
                                .toInt()
                        }
                        return 0xFF000000.toInt() or
                            (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
                    }
                    // Every sampled point, midpoint included:
                    // ends-only passed teal-to-pink at 3.6:1
                    // in the middle (guardian HOLD).
                    val worstSample = gradientSampleArgb(
                        c.accentArgb, c.fadeArgb
                    ).minOf { sample ->
                        argbContrast(c.onAccentArgb, blended(sample))
                    }
                    assertTrue(
                        "$where onAccent worst gradient sample " +
                            worstSample,
                        worstSample >= 4.5
                    )
                }
            }
        }
        // Custom extremes and a worst-case white-to-black fade.
        for (spec in listOf(
            WidgetColourSpec(preset = -1, customArgb = 0xFFFFFF00.toInt()),
            WidgetColourSpec(preset = -1, customArgb = 0xFF0000FF.toInt()),
            WidgetColourSpec(
                preset = 15, fadeArgb = 0xFF1C1917.toInt()
            ),
            WidgetColourSpec(
                preset = -1, customArgb = 0xFF808080.toInt(),
                fadeArgb = 0xFF7F7F7F.toInt()
            )
        )) {
            for (dark in listOf(false, true)) {
                val c = widgetFaceColours(spec, appDarkTheme = dark)
                assertTrue(
                    argbContrast(c.accentTextArgb, c.faceArgb) >= 4.5
                )
                assertTrue(
                    argbContrast(c.accentGraphicArgb, c.faceArgb) >= 3.0
                )
            }
        }
    }

    @Test
    fun `q4 counts partition and staged is not active`() {
        // 6 running (2 moving, 4 staged) + 22 waiting + 3 picks.
        val s = summary(
            active = 28, running = 6, uploading = 6,
            preparing = 4, enqueueing = 3
        )
        val counts = widgetCounts(s)
        assertEquals(2, counts.active)
        assertEquals(7, counts.preparing)
        assertEquals(22, counts.waiting)
        assertEquals(
            28 + 3, counts.active + counts.preparing + counts.waiting
        )
        assertEquals(
            listOf("2 active", "22 waiting", "7 preparing"),
            widgetChips(s)
        )
        // All staged: stage headline, never "Uploading".
        val staged = summary(
            active = 6, running = 6, uploading = 6, preparing = 6,
            stage = "Sealing…"
        )
        assertEquals(WidgetMoment.WAITING_STAGE, widgetMoment(staged))
        // Failed outranks paused, paused still named.
        val failedPaused = summary(paused = 4, failed = 2, completed = 9)
        assertEquals(WidgetMoment.FAILED, widgetMoment(failedPaused))
        assertTrue(
            widgetHeadline(failedPaused, null, null).subtitle
                .contains("4 paused")
        )
    }

    @Test
    fun `q4 idle has no news and corner tab words are honest`() {
        assertFalse(widgetHasNews(summary()))
        assertFalse(widgetHasNews(summary(completed = 140)))
        assertTrue(widgetHasNews(summary(active = 1)))
        assertTrue(widgetHasNews(summary(paused = 1)))
        assertTrue(widgetHasNews(summary(failed = 1)))
        assertTrue(widgetHasNews(summary(enqueueing = 1)))
        assertEquals(
            "Card · 2 failed · 5",
            cornerTabLabel(
                TransferWidgetKind.CLEAN_CARD,
                summary(active = 3, paused = 2, failed = 2)
            )
        )
        assertEquals(
            "Island · 1 failed",
            cornerTabLabel(
                TransferWidgetKind.ISLAND, summary(failed = 1)
            )
        )
        assertEquals(
            "Capsule",
            cornerTabLabel(TransferWidgetKind.CAPSULE, summary())
        )
    }

    @Test
    fun `q4 drag settles clamped and snaps only near an edge`() {
        // Mid-screen drop rests where dropped.
        assertEquals(
            400f to 300f,
            settleWidgetOffset(
                400f, 300f, 380f, 90f, 1280f, 800f,
                margin = 12f, snapWithinPx = 24f
            )
        )
        // Within 24 of the left/top edges: snap.
        assertEquals(
            12f to 12f,
            settleWidgetOffset(
                30f, 20f, 380f, 90f, 1280f, 800f,
                margin = 12f, snapWithinPx = 24f
            )
        )
        // Beyond the right/bottom: clamp to the margin box.
        assertEquals(
            (1280f - 380f - 12f) to (800f - 90f - 12f),
            settleWidgetOffset(
                5000f, 5000f, 380f, 90f, 1280f, 800f,
                margin = 12f, snapWithinPx = 24f
            )
        )
        // Narrow content: faces shrink below the old floor.
        assertTrue(cleanCardWidthDp(300f) <= 276f)
        assertTrue(widgetPanelWidthDp(300f) <= 276f)
        assertTrue(pillWidthDp(300f) <= 276f)
    }

    @Test
    fun `q4 suppression reasons name every holder`() {
        assertTrue(
            widgetSuppressions(
                Route.Files(), enabled = true, miniPlayerActive = false,
                fullscreen = false, preferencesLoaded = true,
                viewerOpen = false
            ).isEmpty()
        )
        assertEquals(
            setOf(WidgetSuppression.VIEWER_OPEN),
            widgetSuppressions(
                Route.Files(), enabled = true, miniPlayerActive = false,
                fullscreen = false, preferencesLoaded = true,
                viewerOpen = true
            )
        )
        assertEquals(
            setOf(
                WidgetSuppression.ROUTE,
                WidgetSuppression.MINI_PLAYER,
                WidgetSuppression.FULLSCREEN
            ),
            widgetSuppressions(
                Route.Preview("v"), enabled = true,
                miniPlayerActive = true, fullscreen = true,
                preferencesLoaded = true
            )
        )
    }

    @Test
    fun `guardian split pane route suppresses like main route`() {
        fun suppressions(
            splitOpen: Boolean,
            paneRoute: Route?
        ) = widgetSuppressions(
            Route.Files(), enabled = true, miniPlayerActive = false,
            fullscreen = false, preferencesLoaded = true,
            viewerOpen = false,
            splitOpen = splitOpen, paneRoute = paneRoute
        )
        // Pane on a shell route: widgets may paint.
        assertTrue(suppressions(true, Route.Files()).isEmpty())
        assertTrue(suppressions(true, Route.Settings).isEmpty())
        // Pane on Transfers/Gallery/viewer/editor: suppressed,
        // named as the split pane, main route still Files.
        for (pane in listOf(
            Route.Transfers, Route.Gallery, Route.Preview("v"),
            Route.NoteEditor(fileId = "n"), Route.Recent
        )) {
            assertEquals(
                "pane=$pane",
                setOf(WidgetSuppression.SPLIT_PANE),
                suppressions(true, pane)
            )
        }
        // Split just opened, pane route unknown: suppress.
        assertEquals(
            setOf(WidgetSuppression.SPLIT_PANE),
            suppressions(true, null)
        )
        // Closed split ignores the stale pane route.
        assertTrue(suppressions(false, Route.Transfers).isEmpty())
        assertFalse(
            transferWidgetVisible(
                Route.Files(), enabled = true,
                miniPlayerActive = false, fullscreen = false,
                preferencesLoaded = true,
                splitOpen = true, paneRoute = Route.Transfers
            )
        )
    }

    @Test
    fun `guardian active excludes stale and staged direction truth`() {
        // Staged upload + moving download: Downloading only.
        val stagedUp = summary(
            active = 2, running = 2, uploading = 1, downloading = 1,
            moving = 1, movingUploading = 0, movingDownloading = 1,
            preparing = 1, stage = "Sealing…"
        )
        assertEquals(WidgetMoment.DOWNLOADING, widgetMoment(stagedUp))
        assertEquals(
            listOf("1 active", "1 preparing"), widgetChips(stagedUp)
        )
        // Stale upload + moving download: Downloading only,
        // stale named stalled, never active.
        val staleUp = summary(
            active = 2, running = 2, uploading = 1, downloading = 1,
            moving = 1, movingUploading = 0, movingDownloading = 1,
            stalled = 1
        )
        assertEquals(WidgetMoment.DOWNLOADING, widgetMoment(staleUp))
        assertEquals(
            listOf("1 active", "1 stalled"), widgetChips(staleUp)
        )
        // Only stale work: no direction, no active chip.
        val onlyStale = summary(
            active = 3, running = 3, uploading = 3,
            moving = 0, movingUploading = 0, stalled = 3
        )
        assertEquals(WidgetMoment.STALLED, widgetMoment(onlyStale))
        assertEquals(
            "No recent progress",
            widgetHeadline(onlyStale, null, null).title
        )
        assertEquals(listOf("3 stalled"), widgetChips(onlyStale))
        val counts = widgetCounts(onlyStale)
        assertEquals(
            3, counts.active + counts.preparing + counts.stalled +
                counts.waiting
        )
        // Both directions genuinely moving still says both.
        val both = summary(
            active = 2, running = 2, uploading = 1, downloading = 1,
            moving = 2, movingUploading = 1, movingDownloading = 1
        )
        assertEquals(WidgetMoment.BOTH_WAYS, widgetMoment(both))
    }

    @Test
    fun `guardian snapshot active ages out on the clock`() {
        val now = 1_000_000L
        val snapshot =
            com.drdisagree.teledrive.domain.model
                .TransferWidgetSnapshot(
                    activeCount = 3, runningCount = 3,
                    uploadingCount = 2, downloadingCount = 1,
                    stagedCount = 0, stalledCount = 0,
                    speedBytesPerSecond = 5_000,
                    speedFreshUntilMs = now + 3_000,
                    movingUploadingCount = 2,
                    movingDownloadingCount = 1,
                    // One upload expires first, then download,
                    // then the second upload.
                    movingUploadFreshUntilMs = listOf(
                        now + 1_000, now + 3_000
                    ),
                    movingDownloadFreshUntilMs = listOf(now + 2_000)
                )
        val atStart = transferStripSummary(snapshot, nowMs = now)
        assertEquals(3, atStart.movingCount)
        assertEquals(0, atStart.stalledCount)
        assertEquals(WidgetMoment.BOTH_WAYS, widgetMoment(atStart))
        // First upload stale: active drops, stalled grows,
        // partition holds, direction still both.
        val aged1 = transferStripSummary(snapshot, nowMs = now + 1_500)
        assertEquals(2, aged1.movingCount)
        assertEquals(1, aged1.movingUploadingCount)
        assertEquals(1, aged1.stalledCount)
        // Download stale too: only Uploading headlines.
        val aged2 = transferStripSummary(snapshot, nowMs = now + 2_500)
        assertEquals(1, aged2.movingCount)
        assertEquals(0, aged2.movingDownloadingCount)
        assertEquals(WidgetMoment.UPLOADING, widgetMoment(aged2))
        // All stale: nothing active, everything stalled.
        val aged3 = transferStripSummary(snapshot, nowMs = now + 4_000)
        assertEquals(0, aged3.movingCount)
        assertEquals(3, aged3.stalledCount)
        assertEquals(WidgetMoment.STALLED, widgetMoment(aged3))
        assertEquals(0L, aged3.speedBytesPerSecond)
    }

    @Test
    fun `guardian gradient midpoint and done chip pass contrast`() {
        // Every preset accent into every preset fade, both
        // faces: words + scrim pass at every sampled point.
        for (accent in WIDGET_PRESET_COLOURS) {
            for (fade in WIDGET_PRESET_COLOURS) {
                for (dark in listOf(false, true)) {
                    val c = widgetFaceColours(
                        WidgetColourSpec(
                            preset = WIDGET_PRESET_COLOURS
                                .indexOf(accent),
                            fadeArgb = fade.argb
                        ),
                        appDarkTheme = dark
                    )
                    val scrim = if (
                        c.onAccentArgb == 0xFFFFFFFF.toInt()
                    ) {
                        0xFF000000.toInt()
                    } else {
                        0xFFFFFFFF.toInt()
                    }
                    fun blended(argb: Int): Int {
                        fun mix(shift: Int): Int {
                            val a = (argb shr shift) and 0xFF
                            val b = (scrim shr shift) and 0xFF
                            return (a + (b - a) *
                                c.accentScrimAlpha).toInt()
                        }
                        return 0xFF000000.toInt() or
                            (mix(16) shl 16) or (mix(8) shl 8) or
                            mix(0)
                    }
                    val worst = gradientSampleArgb(
                        c.accentArgb, c.fadeArgb
                    ).minOf { sample ->
                        argbContrast(c.onAccentArgb, blended(sample))
                    }
                    assertTrue(
                        "${accent.name}->${fade.name} dark=$dark " +
                            "worst=$worst",
                        worst >= 4.5
                    )
                    assertTrue(
                        "${accent.name} done chip dark=$dark",
                        argbContrast(
                            c.doneChipTextArgb,
                            c.doneChipBackgroundArgb
                        ) >= 4.5
                    )
                }
            }
        }
        // The named dip: teal into pink.
        val tealPink = widgetFaceColours(
            WidgetColourSpec(
                preset = 5,
                fadeArgb = WIDGET_PRESET_COLOURS[10].argb
            ),
            appDarkTheme = false
        )
        assertTrue(
            gradientSampleArgb(
                tealPink.accentArgb, tealPink.fadeArgb
            ).size == 21
        )
    }

    @Test
    fun `guardian session state survives suppression`() {
        val session = TransferWidgetSessionState()
        fun data(active: Int, completed: Int) = TransferWidgetData(
            summary(
                active = active, running = active,
                uploading = active, completed = completed
            ),
            emptyList()
        )
        // Activity starts visible: announce deadline set.
        session.observe(data(2, 0), suppressed = false, nowMs = 1_000)
        assertTrue(session.announceUntilMs > 1_000)
        session.setPanelOpen(TransferWidgetKind.CLEAN_CARD, true)
        // Batch finishes inside a viewer, long past the flash
        // window: no deadline yet, panel still open.
        session.observe(data(0, 2), suppressed = true, nowMs = 2_000)
        assertEquals(0L, session.doneUntilMs)
        assertTrue(
            TransferWidgetKind.CLEAN_CARD in session.panelOpenKinds
        )
        // Return a minute later: All done flashes from return,
        // session done count intact.
        session.observe(data(0, 2), suppressed = false, nowMs = 62_000)
        assertTrue(session.doneUntilMs > 62_000)
        assertEquals(2, session.data!!.summary.completedCount)
        // New work starts suppressed, still running on return:
        // announce from return, not expired unseen.
        session.observe(data(1, 2), suppressed = true, nowMs = 63_000)
        session.observe(data(1, 2), suppressed = false, nowMs = 90_000)
        assertTrue(session.announceUntilMs > 90_000)
        // Started and finished suppressed: All done wins.
        session.observe(data(0, 3), suppressed = true, nowMs = 91_000)
        session.observe(data(1, 3), suppressed = true, nowMs = 92_000)
        session.observe(data(0, 4), suppressed = true, nowMs = 93_000)
        session.observe(data(0, 4), suppressed = false, nowMs = 120_000)
        assertTrue(session.doneUntilMs > 120_000)
        assertTrue(session.announceUntilMs <= 120_000)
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
