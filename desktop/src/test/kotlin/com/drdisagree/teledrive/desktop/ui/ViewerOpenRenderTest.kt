package com.drdisagree.teledrive.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.SavedStateHandle
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.desktop.di.desktopModule
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.drdisagree.teledrive.presentation.platform.UrlOpener
import com.drdisagree.teledrive.presentation.preview.PreviewContentResolver
import com.drdisagree.teledrive.presentation.preview.PreviewViewModel
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * Proof gate for the 2026-12-10 "nothing opens" failure: every viewer
 * open crashed resolving ArchiveExtractionQueue from Koin. This test
 * opens each file type through the REAL desktop DI graph and the real
 * DesktopPreviewScreen over a real (temp) catalogue with real local
 * files, and asserts the viewer composes showing the file. It fails
 * on the shipped graph and must never be weakened.
 */
@OptIn(ExperimentalTestApi::class)
class ViewerOpenRenderTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        stopKoin()
    }

    private data class Fixture(
        val id: String,
        val name: String,
        val mime: String,
        val category: FileCategory,
        val localFile: File
    )

    private fun seed(root: File): List<Fixture> {
        val media = File(root, "media").apply { mkdirs() }
        fun write(name: String, bytes: ByteArray): File =
            File(media, name).apply { writeBytes(bytes) }

        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII="
        )
        val pdf = (
            "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n" +
                "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n" +
                "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\n" +
                "trailer<</Root 1 0 R>>\n%%EOF"
            ).toByteArray()
        val zipFile = File(media, "bundle.zip")
        ZipOutputStream(zipFile.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("inside.txt"))
            zip.write("hello from inside".toByteArray())
            zip.closeEntry()
        }
        return listOf(
            Fixture("f-video", "movie.mp4", "video/mp4", FileCategory.VIDEO, write("movie.mp4", Base64.getDecoder().decode(TINY_MP4))),
            Fixture("f-audio", "song.mp3", "audio/mpeg", FileCategory.AUDIO, write("song.mp3", Base64.getDecoder().decode(TINY_MP3))),
            Fixture("f-image", "photo.png", "image/png", FileCategory.IMAGE, write("photo.png", png)),
            Fixture("f-pdf", "report.pdf", "application/pdf", FileCategory.DOCUMENT, write("report.pdf", pdf)),
            Fixture("f-txt", "notes.txt", "text/plain", FileCategory.DOCUMENT, write("notes.txt", "plain notes".toByteArray())),
            Fixture(
                "f-html", "page.html", "text/html", FileCategory.DOCUMENT,
                write("page.html", "<html><body><p>hello</p></body></html>".toByteArray())
            ),
            Fixture("f-zip", "bundle.zip", "application/zip", FileCategory.ARCHIVE, zipFile)
        )
    }

    @Test
    fun everyViewerTypeOpensThroughRealGraph() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        // Headless CI has no GPU/audio stack; native libmpv load wedges
        // there. The gate proves the open path + DI graph + preview
        // composition for every type; engine playback is PC-proven.
        System.setProperty("teledrive.disableMpv", "true")
        val root = Files.createTempDirectory("teledrive-viewer-test").toFile()
        val fixtures = seed(root)
        val fakePaths = object : AppStoragePaths {
            override val filesDir: File = File(root, "files").apply { mkdirs() }
            override val cacheDir: File = File(root, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val koin = startKoin {
            allowOverride(true)
            modules(desktopModule, module { single<AppStoragePaths> { fakePaths } })
        }.koin
        runBlocking {
            val dao = koin.get<FileDao>()
            fixtures.forEach { fixture ->
                dao.upsert(
                    FileEntity(
                        id = fixture.id,
                        folderId = null,
                        name = fixture.name,
                        sizeBytes = fixture.localFile.length(),
                        mimeType = fixture.mime,
                        category = fixture.category,
                        localPath = fixture.localFile.absolutePath,
                        contentHash = null,
                        chatId = null,
                        messageId = null,
                        remoteFileId = null,
                        remoteUniqueId = null,
                        backupState = BackupState.NONE,
                        createdAt = 1L,
                        modifiedAt = 1L,
                        addedAt = 1L
                    )
                )
            }
        }
        fixtures.forEach { fixture ->
            val viewModel = PreviewViewModel(
                savedStateHandle = SavedStateHandle(mapOf("fileId" to fixture.id)),
                fileRepository = koin.get<FileRepository>(),
                trashRepository = koin.get<TrashRepository>(),
                transferRepository = koin.get<TransferRepository>(),
                settingsRepository = koin.get<SettingsRepository>(),
                contentResolver = koin.get<PreviewContentResolver>()
            )
            println("ViewerOpenRenderTest opening ${fixture.name}")
            runDesktopComposeUiTest(width = 1280, height = 800) {
                setContent {
                    MaterialTheme {
                        ProvideDesktopPlatformActions {
                            DesktopPreviewScreen(onBack = {}, viewModel = viewModel)
                        }
                    }
                }
                // Bounded wait instead of waitForIdle: player panes keep
                // perpetual work (mpv loop, spinners) and never go idle.
                waitUntil(timeoutMillis = 15_000) {
                    onAllNodesWithText(fixture.name, substring = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                if (fixture.id == "f-html") {
                    // This offscreen scene has no Swing interop host,
                    // so HtmlViewer must land in its named fallback
                    // state — not crash the composition with
                    // "LocalInteropContainer not provided" as it did
                    // on Windows CI. The real engine (scripted counter
                    // fixture) is proven by HtmlViewerFixtureTest
                    // where the system web engine can start.
                    waitUntil(timeoutMillis = 15_000) {
                        onAllNodesWithText("Open in browser")
                            .fetchSemanticsNodes().isNotEmpty()
                    }
                    waitUntil(timeoutMillis = 15_000) {
                        onAllNodesWithText(
                            "The HTML engine is not available in this window."
                        ).fetchSemanticsNodes().isNotEmpty()
                    }
                }
                setContent { }
            }
            println("ViewerOpenRenderTest opened ${fixture.name}")
        }
        root.deleteRecursively()
    }

    private companion object {
        // Real 1s media: zero-byte files make libmpv retry forever on
        // Windows CI and the test body never completes.
        const val TINY_MP4 =
            "AAAAIGZ0eXBpc29tAAACAGlzb21pc28yYXZjMW1wNDEAAAAIZnJlZQAAAxBtZGF0AAACrQYF//+p3EXpvebZSLeWLNgg2SPu73gy" +
            "NjQgLSBjb3JlIDE2NCByMzEwOCAzMWUxOWY5IC0gSC4yNjQvTVBFRy00IEFWQyBjb2RlYyAtIENvcHlsZWZ0IDIwMDMtMjAyMyAt" +
            "IGh0dHA6Ly93d3cudmlkZW9sYW4ub3JnL3gyNjQuaHRtbCAtIG9wdGlvbnM6IGNhYmFjPTEgcmVmPTMgZGVibG9jaz0xOjA6MCBh" +
            "bmFseXNlPTB4MzoweDExMyBtZT1oZXggc3VibWU9NyBwc3k9MSBwc3lfcmQ9MS4wMDowLjAwIG1peGVkX3JlZj0xIG1lX3Jhbmdl" +
            "PTE2IGNocm9tYV9tZT0xIHRyZWxsaXM9MSA4eDhkY3Q9MSBjcW09MCBkZWFkem9uZT0yMSwxMSBmYXN0X3Bza2lwPTEgY2hyb21h" +
            "X3FwX29mZnNldD0tMiB0aHJlYWRzPTIgbG9va2FoZWFkX3RocmVhZHM9MSBzbGljZWRfdGhyZWFkcz0wIG5yPTAgZGVjaW1hdGU9" +
            "MSBpbnRlcmxhY2VkPTAgYmx1cmF5X2NvbXBhdD0wIGNvbnN0cmFpbmVkX2ludHJhPTAgYmZyYW1lcz0zIGJfcHlyYW1pZD0yIGJf" +
            "YWRhcHQ9MSBiX2JpYXM9MCBkaXJlY3Q9MSB3ZWlnaHRiPTEgb3Blbl9nb3A9MCB3ZWlnaHRwPTIga2V5aW50PTI1MCBrZXlpbnRf" +
            "bWluPTUgc2NlbmVjdXQ9NDAgaW50cmFfcmVmcmVzaD0wIHJjX2xvb2thaGVhZD00MCByYz1jcmYgbWJ0cmVlPTEgY3JmPTIzLjAg" +
            "cWNvbXA9MC42MCBxcG1pbj0wIHFwbWF4PTY5IHFwc3RlcD00IGlwX3JhdGlvPTEuNDAgYXE9MToxLjAwAIAAAAAhZYiEABL//vet" +
            "34FNwys1a7pXOLSVreQDky2wRNRWni73AAAACkGaJGxD//6pnTQAAAAIQZ5CeIIfAscAAAAIAZ5hdEP/BMQAAAAIAZ5jakP/BMUA" +
            "AAN2bW9vdgAAAGxtdmhkAAAAAAAAAAAAAAAAAAAD6AAAA+gAAQAAAQAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAABAAAAAAAA" +
            "AAAAAAAAAABAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAgAAAqB0cmFrAAAAXHRraGQAAAADAAAAAAAAAAAAAAABAAAA" +
            "AAAAA+gAAAAAAAAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAAAAABAAAAAAEAAAABAAAAAAAAkZWR0cwAA" +
            "ABxlbHN0AAAAAAAAAAEAAAPoAAAQAAABAAAAAAIYbWRpYQAAACBtZGhkAAAAAAAAAAAAAAAAAAAoAAAAKABVxAAAAAAALWhkbHIA" +
            "AAAAAAAAAHZpZGUAAAAAAAAAAAAAAABWaWRlb0hhbmRsZXIAAAABw21pbmYAAAAUdm1oZAAAAAEAAAAAAAAAAAAAACRkaW5mAAAA" +
            "HGRyZWYAAAAAAAAAAQAAAAx1cmwgAAAAAQAAAYNzdGJsAAAAv3N0c2QAAAAAAAAAAQAAAK9hdmMxAAAAAAAAAAEAAAAAAAAAAAAA" +
            "AAAAAAAAAEAAQABIAAAASAAAAAAAAAABFUxhdmM2Mi4yOC4xMDIgbGlieDI2NAAAAAAAAAAAAAAAGP//AAAANWF2Y0MBZAAK/+EA" +
            "GGdkAAqs2UQmwEQAAAMABAAAAwAoPEiWWAEABmjr48siwP34+AAAAAAQcGFzcAAAAAEAAAABAAAAFGJ0cnQAAAAAAAAYQAAAAAAA" +
            "AAAYc3R0cwAAAAAAAAABAAAABQAACAAAAAAUc3RzcwAAAAAAAAABAAAAAQAAADhjdHRzAAAAAAAAAAUAAAABAAAQAAAAAAEAACgA" +
            "AAAAAQAAEAAAAAABAAAAAAAAAAEAAAgAAAAAHHN0c2MAAAAAAAAAAQAAAAEAAAAFAAAAAQAAAChzdHN6AAAAAAAAAAAAAAAFAAAC" +
            "1gAAAA4AAAAMAAAADAAAAAwAAAAUc3RjbwAAAAAAAAABAAAAMAAAAGJ1ZHRhAAAAWm1ldGEAAAAAAAAAIWhkbHIAAAAAAAAAAG1k" +
            "aXJhcHBsAAAAAAAAAAAAAAAALWlsc3QAAAAlqXRvbwAAAB1kYXRhAAAAAQAAAABMYXZmNjIuMTIuMTAy"
        const val TINY_MP3 =
            "SUQzBAAAAAAAI1RTU0UAAAAPAAADTGF2ZjYyLjEyLjEwMgAAAAAAAAAAAAAA//tAwAAAAAAAAAAAAAAAAAAAAAAASW5mbwAAAA8A" +
            "AAAoAAAhXQALCxERGBgYHh4kJCQrKzExMTc3PT09RERKSkpQUFZWVl1dY2NjaWlvb292dnx8fIKCiIiIj4+VlZWbm6Kioqiorq6u" +
            "tLS7u7vBwcfHx83N1NTU2trg4ODm5u3t7fPz+fn5//8AAAAATGF2YzYyLjI4AAAAAAAAAAAAAAAAJAV8AAAAAAAAIV2Kl3DtAAAA" +
            "AAD/+1DEAAAKLEMuVZSAAYEVZiM60AAHqsOOM4XTZPGhwQgcWB9eHxgcRgQeieWzLloPqDsTa/D4YFAUBAMCgkQMTmjRo2wfeIAQ" +
            "BDE4P8EHTnT5zl/Ocv7un3cuD4Pg+HwQDEoAwf0gAQgAAQQAGGo6GHtxCABDFORkaDG0yjW4hQCBxvsHSnZzMDiiZiWExhGEi3uv" +
            "1sEdAdPgOUSYLV+FqHaMKJb/juGGEuJEev/kiZF4vGJd//LpkXi8iXS7/EQVBURHv+CqAAAABHlvN7pb//tSxASCCHAhLf3RACF/" +
            "iuFRz9RIWUspMAAFHAAEIGG4O8mrRhmLAXmDgGgEBjAMAgEBTOu/Zc6lWZp1+qhKOHvyrf+tdv9X6v3pxvv//vABBgUEmOiAZ/R5" +
            "viZGEoh5ZnszrGZ4SHmmEuAqgHFXCBo9QgaARwGgX6BksigKAQWWRQvmiCfb8vKV+6jqBnXuSnW6YvTl3o69Rotq9yvtRb+437p0" +
            "wZQt7rTt8xf1oTWATASQFIwFABxMBzAuDAyAW8wd0SAMy4jODMYxGYwbQE7/+1LEEIIL/FcKL+xGwUIEYeW/7EjNlSjJDE3NeOWy" +
            "TYDUMFmmy6z1U2+kKtqJyKNok/dWih6zHeIPRvTkFffrY5rOSj23611WsHPc9zzw9UZzTdAEJKgoGADKSk1xiO/3TBzAsozB1XKM" +
            "vSCzDB1QPk9CkNmdjW2k1jAMwLkN38p8AfTXqy+jLi9O4hX9aO2xv/GU/+2nLG7GJjO8jqTlEem64coA0IpUZMXmWohoDubz6GCW" +
            "BipkH7CqZAIGBmCIgaRsl5lSRxmZ3/BuyyBsDf/7UsQWAgnQIxDN/0JBLYQiGb/sSGexNul9+jyH5R6tyZ1yPT3f77R99kgcR8m0" +
            "ZQXtS1f5bQJhIg0oQBmRDhqKedNbGDNhKplbCS2ZUuEsmDPAaB2sWaqymkLRo9SZKTp0RukBwM7MIt927/Z91oY/Pprc9zuhDU2e" +
            "r+X9sWlbKf/fAFBBjsiGPjKZZUxpymmC+iDhlIkBsZP+IDGCrAkZoKcZQMm0oxw06asSiQc6sus9eddsCzdgo7vf+xleH9ik/ivK" +
            "SFuj7ldWr+7orRr6//tSxCcDCfQlDK5/YkFHhKGFv+xIP02gEChnJSbozHz9JhEwXYZy+tmGcDBeRhFoIaftdG7RhscCa90GaHhd" +
            "t/JXSVwtkN1LKnbFKsUXZIO+p1+53TO6dO5lGldbd+q5DtF/7WV30aaVMBGAUzASQHYwGIDFMCvBhjBnhMkyy2VfMrgEsTBdQVg0" +
            "BnM5GDgE06OsNpKg4ZadFbWq276xTLv0cM66lyKWZKui4qz7XbXijN2b/1LfR0PZ3XLAn6vZ9yhUYJCZmA4bOonlXxg9ITf/+1LE" +
            "NAILGFUKD+xGwQuEodW/7EiZmkmHmZChOpg9gHAevOmxvJpzgaXmmTmqKD/0lfBNvCVOO7V9/Jffn/317nN/Tb/+n2daAAAQAWg/" +
            "NZG3VhkqQuIAfMB8JgxalTjr6UMMBlCcyVK4sirDPGarOQY1tT/f37fnOr+j7fT2avsX/1U6YAHhgzMXNoSjz7MwfAJOM0HSEjMt" +
            "glQwfUDXPWmjYHg0tzNE0DIjRIt/KekB8zvrzWR6vp3/s/+nu/39v/T//+kAAAAwQuYkF5iUkP/7UsREAAeIHSnse4IhAwRhxb/s" +
            "SGMkCZfhBgeAaiY2G0KmNJBoJgaYHYY6OCpR0kZ6bxwRw0BgazfV2VK8j6P1P9ND1env/2/7P7PVXLHP29QqdKwkyoMNbOTtJAxt" +
            "x5TuY71O1EesxuAsDu4M09nM6YjNbcxktVJDdIDiduHve/f/kfuzN/9X9P6//T/pt//ZAAAAAnhO9ZY3WHKUiMAM2YCIQxiKJkHD" +
            "UIYMCqynlT6Lir1njNsdzP39X9n29X/bX//V9n/q/3CoIiITNw82//tSxGOCCPwjEW5/QkEABCIVv2xIw+PVnTH+IIPWX/w9ECED" +
            "IBDFPYlDXHo0N1M61jGjZMeGJXUB91bKcfk/t3937P/dX6v3ff0XORod/0elMaEcxmajIC1M42owRQRzMe5iwTHghF8wO0FIAjmN" +
            "QRvBScu3Gvig0KttIb+Ar87639bkfDVtF07Z7vHO+j+tX9P20wZ/R/8qDEStUPBQGODQR04hYMVUT85IqCTjrFFMVQHQ4lZM1STI" +
            "EYxuLMHHWcSuoDjLueb1+j+S+/R//d//+1LEfYIG9B0r7HuCIQyEYdW/bEj0XVa3y9P+qRUAAGIQQUxCLjDhNMToYyRFTAvQ3IxX" +
            "xsQMVVDYjAnAPsq1iK4dkke6OcQOPAoFnrw9ljpWtG32frR6u6/9/qp/9nlkf6++nV/eA6YWyiUl+iw4CoPtswpgijTFTGNKYI4w" +
            "pQKz4eMxgw1wB0FgI2EWPyuQp1+3q6f1f+r/b//9F++//+8AAGIWMQC8w2TDECHMfxYwKoN7MUJbVzE4g20wIkEAC9sSznaHnxfH" +
            "FBDwWFUV8f/7UsSeAgj8JQwOf2JBAoQipb9sSEr5dvkvb0d92napPV3U/uf/t/O/9oiBCAMgEDwYOYFJhuA6GQeMqe6WQ569jQmQ" +
            "YFIezFmrvZmzwZTvmHnamETCByEOlqfJ/8bXZ+p+2j2/3f/9P0bL/7l72bn/oSoARJGMSIYoNpi9dGULuYGaJLGL4R5Ri4YkIYE8" +
            "CtmFQgCnDgRQ5pPNiCR4Wb2RXh+KZfXo4uzpXV9bn7v8pUlzin43een9KLHomdPdtl0+K3424xoBzNIDNcEA6upz//tSxLeCCRwj" +
            "ES5/QkDsg6P1n2RMDHgiY1KFCyNQgCOjDGwO8DpjUA0QwAMrsEDIVaAw4ZAsGMYTZQM02vqfRnut+uo8y8urKMe01CFN5ZjjlTPS" +
            "GbNsUTV+VRYjmzRMbnGqUr1eMHHn6Cxs1QAA4i3+jChcwUqMGVTFbYwE4JdMK1SxTCnglMwDcCoALsIdg7acUoGTlWyK89m3HM93" +
            "XQryX3VBizt9237Ovjv/2W0/oMBRAGDAlAAAwPsBNMHIAxDEHQn82vZMrNpPCmzEFAT/+1LE04IIhCMRDn9CQSEK4dXtiNCg9vFT" +
            "WsDM4QQynzTE6NBgGZnAErqCBy0W60gJ7aVQoYvzXRsuZXa2rNItHVHF3+j7upY/Xh9vyvP13ud5fDsdkVgb9/VwUNYG/XndH0nJ" +
            "UhNgG8aeG8v7/Qq0+I4qAAAiNpaMVJDDEEw12Mc+TAXQx4wxRiIML7DEjAOgOcyFg2AAHojxGwjqi1Cb94eyx9WnZovb9afVbS5p" +
            "BvuXx9f/nqPyCbu7fitSMUIqvvFAJkYMi0DNtDA8ejzDnP/7UsTrAgpQIwyuf2JBjIshAc/USAeA18056Nc4B+jDlQO0DvjoA0s3" +
            "gMruMDHGSAwoeAHgMVwh5QM00Ha7Noym6q3ZqM4/r/KvEfjftSvs337stvt7/ce/dIFQf/u/oXX3Zt3f6Xr3/9llG9FfctcDY4Ul" +
            "8xjRp2b2LO3feR7FAAAAECMMoYoSmFoBhDuYr9GAkBkZhS7FSYUAGLmASgdBmbZsw4elPGSDOyLMKor7mrD+oX8jp76u/0+j/0p/" +
            "9v/vb1+xYofMAzAECIC9MCjA//tSxO4CCJghFy3/QkHxk+CB/gjZEzBLgFIwscEtNJoJOTR9QUUwr4CeOOqczWozGioMNzEwGV0Z" +
            "HjmK+DbuvpOi9eVB+ghZQ+pSGPlDlbhJFV0WPRSHlvrdch6xUu06byQsNPX3KYtt6B84KvKnUOu3EkalAACzO+vMHFAAVgVUMAuz" +
            "AIQmYwZBMOMGDCXjAAgK8yUI0QIe5HGAjU1WqTXzJ+gputZv2s6OQ+0X0Ku/fo2dn1VM74y5Du2/1BNlannREBAAmAmAEYOBCjA3" +
            "ABD/+1LE6wIJ8CMTLf9CQeSKoNXP1EkwZMBXMOkBNDX/SVA12YFYMOZAvzuzYNGNoyG4zD2WMBHoZAbdI/MV3Z9ylqsdlVX94/e+" +
            "V2V7JTWztlfR98x7Tdusl141HTffb+Jbude396lTM/v7PSdtcz78iJo9Yfyej6Oz94I+f77OTgAAIym6jChswE0BDKBdowBQLDMF" +
            "LVyTBPArkhAzDQ0zWiykYC1Q1iUJk940zZgt9+xHudR92Zu8+hAw894rXTp16f0y/+rM//cQBkMQGcgCDv/7UsTkggisIxON/0JB" +
            "rIrhVf4I2MGdeFhhmIFuaowLFmpKgbJhkgEgB0NZgZzXYGLmEBguxgLmkLaDXIwzQQdrr3dUyb/ROvocecvH4uecVuD9KYbt61w/" +
            "S4jPqmWNuSKIjKjRrTVGqacXQlA/LXJRorpdAFE5iUgGEDaYFXwEwZgB4l0YKRJjGCaiVRgCoLiapRGxFQeLg9FGs0oGnNk9gDkI" +
            "xqytaMm7tZ01h5VTiy27rfv3x2yyMW/eFY7QZyJvS+iqmphkjyKbFSYLmOA6//tSxOoCCdQhFy3/QkHhGiDh/gjZZjAhNTTmIHML" +
            "KARDSiQhY0hIBsMK/AZwOKJIDLieAw6qQCJkDQsBk43CyYHU273846Ff3O74u8hEWtMW7kmjw44+h+2FmbaTBR+2qVv7ICuLR7IN" +
            "mRPXNUj1qmxpdPYAVTGhbMNpQwFASr/gCMWgC/BMAfGGTAVgegDQbhA0aSQNfAQFNuFI0DAwJqQhXNEFva1dSzNv6M65kYrtH5nH" +
            "iyH4cKfP7rrWelli7kqTG0FDBF2hitE8MXqsi7P/+1LE5IIJJCEVLf9CQZsKoQXP1EgJvrsAhIVFMnEjRAMM8h/JMiEAQ+QhiAPe" +
            "mZCgHB5rKZ65mEPRDzjh6o9Hbm2PXfKPqoJcVQrbqTblG7hVwur3bBGqU7tXd1pM77xrCq52+SFMw6627WoAAABxZyrQNBCImSsB" +
            "3uCBmDBlzsMGYZQwDwcTSoNIAW/GzCiBs9EaX3019Ht/U79v/VQrdrfq++77GEKdKf5JfYgGMoq4ygVNHBjeAE+UGMh4FM+Pzrz3" +
            "kAzMhMCk8pgM6cDA3v/7UsTqgwscIwyuf2JBkYqhRc/USEZ5hGeLZj124JzLn6CK9KJ5Diy3kE0sddpgZc4hMqxY42LC5xCMycU0" +
            "5vcg61gxQwwZJIGKaKOCRkXDgEGtfQwmlY+4dTPMAuAVzADwJIlA/zAGAf4wGsYpMMCvpzC/RhcwKoHsOd6zlVk8AaPbHQ0bKDBj" +
            "8In7COlnf5ijvz7nBodItPMcXQytyGMFEZV4QrXXnxcUYTuYh06pajoJzR06hhAaTHPYRQPqe8JrMGDkwfAj4Wx5DYoUIIAY//tS" +
            "xOmCC8hVCA5+okFMhGHlv2xI/ExmQMmpwscwFphY4GIaTwOPGkBgUBhWwBIBws+gZPTIGAlIABMwBCuF+h8lg6hdrV1cxWsS0ENT" +
            "SS8lrRZruAKRRv3SlaluXx+m5rralu35mj3dxQ3rkLt7XDALQFQwAYCTCgH8YBaD+mBKDEhiDd8IYgYMJGBng951HccsvHgkp7Rg" +
            "BxgmM2OQuctnZnsrawTa00hHP2D0MSL5OMei9ZOip7+UVJUtYpMxt5t5boclC3ntinXp20OrVer/+1LE7oIIQB8djXsiYZ6EYeW/" +
            "bEigqhBkAVmZQ8amEJy8iGFiAhppNJJiaPkB1mFZgBYHBjoBkhKAGqUDBcwAwKVgwKM8UTi3bur50ly5DSojchGl9Gj/LbkoIS6u" +
            "z0Wtcz6HeLxethfdY/j70ayT6jAKAFMwAECQMAFA/TAPgfowL0YfMUcvVTFBRg8wPIHuOz9Tm2c8AuPZQzjQMiMGPwifsJ3+kJv6" +
            "Tgq6r/bm0NNMA+Ipl67l1bWV91ilKCYSF3v23GlP19zSi0T+cNZ99//7UsT3gg5gVwgv7GbBe4fhWc/USJlFyg9hZTTbMeEM8BN6" +
            "EP0bMTMIg4VlCDghB6KxKjzozHsyR0DPYWMulM6aZ0YetP1P4r/Z9hS9VX02/fmNGURKaCVybkMW5mne2Hm170UAACIQlUwqNhAZ" +
            "zAi6Mb38wKYSsMSjkSDEjBKAwM8F3OMuDckw48jOgOjZAAiF3Mkdi3nrvP5+//f2PU3AD1XmnvqY+QuouKzxqpk5iwtbnLRWo3Z0" +
            "ptTuWaJhtjrBsvX4d451VKzKA9M8jQ2A//tSxOyDzHxVCA/sRsFhh+FBz9RIQzrKCMMiBxzUwzrc1D4GjMMLAEAOSHYDJSmAgvQM" +
            "T1wDDJmCxEY4mTi3Z9/ZR9Sv0FqN2OTI3oFSck5RutNbVp68eZYGzSvPPs7EmCbkFNIonij1Vhlbzj7nJPKN6OwNKjAGAEEZAeDA" +
            "FQNcwFAG0MDhFTzGEqRUxfMVBMEKBrjrdk4lhOmNDuVU3cJHiBocgn7CLd+vKv+8fuG9b9DXFVTlZKftZdR1OTb+jL+uQka/oVSt" +
            "Gm703UiiFFj/+1LE7AIMYFcID+xGwS6EIumvaEjLyA0gfN5Kj3l8yERVj3ss+PZUT4yAAFzuUEyVlCroYxwmGHac0RrXUP3rLVqy" +
            "fnTn1p8rOXMo/TXdQ+ln3uvyqKDSaNaH3I0BY0tzJIecmABQmYA6AmFgCLMAkA9jAbwfMwSQYCMfFudDHnBfQwVMHtPS/joHg8FH" +
            "PUcjiBIaL2KQuctnZdkeuDdK17FH3RJQhDbQ3E7yV5UgdHpuh/TnN9hqPtbXSpx1FEoJUBVizgoDix50S7IaYTHKcf/7UsTyggy4" +
            "QQ0uf2JBnYrhAc/USDKMQgyB0AQZwWmqlRxR6f/AGS0N2f3/IJ+tDQmSOBkBtAiAYoOgGAkOBieAAYXIwX9HKKJxbt6/nBfsJ6LL" +
            "kJ7/Rsf+u8sxCEd/+79w79mdVu+r+2oAACIFFUwMKRgpGFU6ZMohgaYgCYuI+TmLSh+5gdwKEcXSmyppvBYcOnmpg48GPPOWwg9d" +
            "UuK17fbyXQiRFS5/e30bC+xVVneXm0H/L236qVXJdNP3Ic7n2JAIyqRDPBHNemI6gwzD//tSxOmCCvRZCg/sRsFNhGHZv2xIDQoI" +
            "1ERRKNPDCYDC8gGMDiJXAxumwMLrQDIlTAxYYwbAhZpDjFTJN19dDrt5ixypeuABao4reWUEZra33KUNS+t1otVzronsJBhBI8YN" +
            "LY7kDaKpAWpUojTeDMzVAAAhBFZMCiYRlEw0mjKtBMDmD9jGS3tgxigPuMEDBQzkqY2ZQN5MThFY1AKHgt5J+xbC2Yw81ut3VTXw" +
            "590M2+7YNv25irZ0x3vUAWNS97ArHUf4x1XmIUaYzAnNHKj/+1LE8gIOPFkIr+xGwTmH4YW/VEjdEE9mIMgIdE9i+2z00G7Me8Eg" +
            "6oqMWXDDG8yvYMZOExYapdEyajeg8a0Etd96Ed2xScWdr07GtDRdWm449NrWhgEtHGN4rXkgMEGvvco7AWs2AAAiKWVMACUKE4xC" +
            "mTL08MD7D6zGynoMxqUPjMEUBQDmac2dVN2Njg2E1ENGgh55y3YOQmjBnZW7ULsbUJdrF1SHWRW3pTYtD0aabbWBMvXtaMpqQ69q" +
            "qakabk1vL1UEiZJHxmQhmnzIcf/7UsTvggswIw8uf2JBporhBc/USMZJhTYUoaLIpeGh6hOxhQAD2Bt8agYfPoGIUsBkiPgYuKIN" +
            "xDKk0Y2T+2uj1167HudGDdDcnuTcIE8ax3bO2lWw6TqsbqRt9Cr79DXB67AA58AvOb2lqQAAAHzAokEknsOiQQiMjdMEwUoyf6lD" +
            "JwFIMFUF05KDSMNcM2kg5B57HXPkE7Dje7qlKnYbo7+336P9Xt5v+l3tWqBP19Rno2mozwb0V562nGHsCEZss8FybGEH8mHYgbx0" +
            "wlGM//tSxOuDCuglDy5/YkFmhGHJv2xIF8ZKdJoXXGWUEYIAq5oZlWPcNb73X7/WM3zX/rf6/lS9wm4rm3rxb1/FuILwZTP4Deb2" +
            "5jj94M+3Y7++p+7fTHw3h2Zz2jZTYbPPZtqXWWiQ3Xztfb5rTaacZr2qSQADAQzMEGoyCxzTGYMF/E/TKEJpUydcTzMGcBoD3eU5" +
            "F/OgWjrZ020jEhxt4pT0mG9f+//+f9R9GQoQ0TJYosyUT2CrK1iXV9FpJdPctyLmH+xdt942lN90y90wY3L/+1LE8QIL7CUPLn9i" +
            "QYaLIUXP1EgtyiHBbkVfGTHGeJm3SHutmIyKQb2VWBu/ieGIYByB0YVSmHZGY3mKKtepQrDjxTL19nUz9X02f+/9c+mpXuv6diPR" +
            "/+xFMALAVDAIwKcwHgEuMD/CYTCZB04z8fgsM9qHQjCjQm865YDczON8p04VAjVRECCOnw/cUl4mlEZdMER625hj0u09BsPdB/tS" +
            "VUuluZqK80z32JbvOwiC+vO9Em0Vw+hpng9ju73vzFRT5ftYnklWDvO/Pnt+0f/7UsTuggi8IR+teyJh7osggc/wSWpqvbzlVCIM" +
            "8OTU0I4JpPr1DCKgrczptWzM48CnzCEwJY6wKMCXDLHk0/sMxPkAL/Up4g99l7dow2V1vTq0Y21+y63buuU4noo67yie6iz/VTSq" +
            "AACGYBEBGGA2ggJgdAQUYRmMlmdHYQZnHYyGYSoENHN5qbHW5tRGG43aaRH4YMFrvxL6QQe1Vd6wH69kH4sQYusJttbSpYjBOHRO" +
            "SUpOwxbY0zOVm2taeakvU8LkjoGl3vQFVWLcblQC//tSxOuCDEw/Ck5/YkEJA+Llr2hI1Bl5kcSUfXWYabEZ+dGpI5wLcfNwmEQh" +
            "bhnLS2QZv6FhGEDAUoAVPAJLIGMzoBlRzgY0H4NzhzS8jv1VbVNr+8/5DhfW/0RSnZ9tWrV6/d/fT9KEfR6PkX0AQBCEAoMAZAYz" +
            "AVALwwLcGFMHAEvjLvZLYy3YS4MHZBkz7uY5KKObazpLo2YsDhttIvLLZyabeFUtfc0e7ubsycj37ruzIyuc6f+vexqECDuJKFI+" +
            "5P32vq7AKgCUQNEkBGH/+1LE9wMPgFUED/CmyTCEIYW/7EiDmPGGgPnJnGGIJGazcwpq6CMmF2BsRXCAgYQ6ZOUYUM7tMdtWV1HH" +
            "jNPQZ6G/Z9zPXn/V/6Jzs2/+tT2OuY/80lWwBEAcmAXAQRgPoHuYIED7GE0jCJn9V1uZ8aMFmFDBBh0eamyWCbOTRtmDmiSODhYt" +
            "d+JfSEdndVYtYdrrfsDfazqqIeTuhFbBIU1zCp0PmDA6Q8OvSoICIJRVB1DjY5K3tPz6Zo26FkOJMlVHWO2PjSsXiym4TJFxEv/7" +
            "UsTwgs5wWQYP8EbBOIrhlb/USOZ+eGoJpvb0e58mEFhkBm5jGgZrmGEGD3AX42XEqiZ+3Gwbpnh2XSd2VHZ2jOW1LfuCRxHyFtl6" +
            "k2+c0L99aLjdnKIs2zFIbTPwsMAFXUHWc67Qo+klAKjAKwG0wHADOMDpBrTCMBTIzoegkM4wFLjCSQcM5BCjVioNXok1s7DOQ+CB" +
            "GwSH5ZTna2ldBaJXtMDSmPNKoKplBljlFKi7x9de86WDiV+/Z7XofrvCnrsakPKc/0sga8j0AxFT//tSxO2CC4hZCq/sRsEgA+N1" +
            "r2hMLGQEJlpYaMmnE0xgqARWZIyi1mRuBDZgnoEAGWI6UGSH5ncQZGOKWxqlPXu431u3vf38+rt0q+3vreQ/96uvV/0r6sv0o1IZ" +
            "AMTAOgHgwIsDpMEYB4DCmxc00SyyxNDHFyzCsgfw6rNTY7JNjKY2fHTQZPBwoWu/EvpCHTOjWWBdadgY2ixK3g+UctqlqYWDp9Jp" +
            "8SJVueUeKXjC1pEKJFV7CUwqp62mkyqBebdepItD5q5hRds2G2DRBMD/+1LE+QIPEIcGL/BGwVoEIZW/7EhLATDAXAGMwIkCcMDy" +
            "BOTCOw9wzwR5qM6hDwDCGAPs58OBCmau8G+eZqCGEBTiy6z2l7O/haV9KjelybeTtsutt9+Jh7W+olH2t6um1xSgV3LWOGMU2+iT" +
            "HTr9N6IAQABwEGYAkAtGB1AiQ4CYmBog6posL+kZwUQiGI8BgRhLgJIYFwC0GCbAkBgmgHUYCoAoMkhLl27Z3fZvhlWvs8ZdNugi" +
            "yt92XxZya/2pp/vRQ1NNTOpPVWyeLr/cpf/7UsTvggyEVwgP8EbBJgQiZb/sSFxvkUgAAVKFSO2v8WBkAAAABAAmNZ4mSg6GDkWm" +
            "C4cGCYBhJgLRN/AJMIACEgIQnBgKXTBoHzDUFTBUCEt3klYoMmFmuW/F6h+gaxA7jmQzBliWbzMZRMJpGzxMJpTvqA5//+J/NEEs" +
            "ANgRnTRU8XOZEyb///9WNYduSuGwOq+tWWzWqb////4flMjjEullff75v8v/////7x8HAAJ7VW/JhABmUnP/41JBg9CKTEFNRTMu" +
            "MTAwqqqqqqoA//tSxPaCjlBXBg/wRsF9CyFV/YjYACkU75dysCQHi1CJJNdaWrVvWXPAU9WdiVyg7Pcq7h3ysRS3+Cv/ljxZ8S//" +
            "/BqHYlOrO01MQU1FMy4xMDBVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV" +
            "VVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVX/+1LE64AM" +
            "VFcKtfEAAqObZjc7gABVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV" +
            "VVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV" +
            "VVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVf/7UsS8g8a0IPtcwYAgAAA0gAAABFVV" +
            "VVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV" +
            "VVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV" +
            "VVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV"
    }
}
