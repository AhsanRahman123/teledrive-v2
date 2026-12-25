import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    id("org.jetbrains.compose.hot-reload")
}

kotlin {
    jvmToolchain(17)
}

val generateBuildInfo = tasks.register("generateBuildInfo") {
    description = "Generates BuildInfo.kt with the version from the version catalog"
    group = "build"
    val version = libs.versions.desktopVersion.get()
    val outDir = layout.buildDirectory.dir("generated/buildinfo")
    inputs.property("version", version)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("com/drdisagree/teledrive/desktop/BuildInfo.kt").asFile
        file.parentFile.mkdirs()
        val content = listOf(
            "package com.drdisagree.teledrive.desktop",
            "",
            "object BuildInfo {",
            "    const val VERSION = \"$version\"",
            "}",
            ""
        )
        file.writeText(content.joinToString(System.lineSeparator()))
    }
}

kotlin.sourceSets.named("main") {
    kotlin.srcDir(generateBuildInfo)
}

compose.resources {
    packageOfResClass = "com.drdisagree.teledrive.desktop.resources"
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":ui"))
    implementation(compose.desktop.currentOs)
    implementation(libs.cmp.components.resources)
    implementation(libs.cmp.material3)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.coil.compose)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.compose)
    implementation(libs.jna.platform)
    implementation(libs.vlcj)
    // UVR vocal separation (spec §7.2): ONNX Runtime runs the MDX-Net
    // models on-device. The Windows build of this artifact carries the
    // DirectML execution provider; where DirectML is unavailable the
    // separator falls back to the CPU provider (the guaranteed floor).
    implementation(libs.onnxruntime)
    // Phase 8 (Archives): the P7-proven engine set — SevenZipJBinding for
    // unencrypted formats + split volumes, Commons Compress for encrypted
    // 7z and two-stage tar.*, zip4j for encrypted ZIP.
    implementation(libs.sevenzipjbinding)
    implementation(libs.sevenzipjbinding.all.platforms)
    implementation(libs.commons.compress)
    implementation(libs.xz)
    implementation(libs.zstd.jni)
    implementation(libs.zip4j)
    implementation(libs.metadata.extractor)
    // HTML viewer (2.1.5): the system Chromium — Microsoft Edge
    // WebView2 on Windows, already installed with Windows 11 and
    // GPU-drawn — embedded through swingwebview (MIT). One jar
    // (~2 MB, natives for every OS inside) replaces six JavaFX jars
    // (~33 MB win) whose WebKit painted every frame on the CPU
    // through JFXPanel; that was the HTML lag and the "Rendering
    // page…" forever label. Nothing downloads at first run and the
    // installer gets smaller. verifyHtmlEnginePackaging below fails
    // packaging if this jar (with its Windows native inside) drops
    // out of the runtime classpath, and verifyHtmlEngineRuntime
    // renders a scripted page from the packaged runtime in CI.
    implementation(libs.webview)
    implementation(libs.coil.svg)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.koin.test)
    testImplementation(libs.cmp.ui.test.junit4)
    testImplementation(compose.desktop.currentOs)
}

// The bundled VLC is a Windows-only payload (win64 archive, libvlc.dll). On any
// other host the tasks must not exist, so Linux builds never download the
// Windows archive or bundle DLLs into a non-Windows artifact.
if (System.getProperty("os.name").lowercase().contains("win")) {
    val vlcVersion = "3.0.21"
    val vlcZip = layout.buildDirectory.file("vlc/vlc-$vlcVersion-win64.zip")

    val downloadVlc = tasks.register("downloadVlc") {
        description = "Downloads the VLC natives archive for bundling"
        group = "build"
        val zipFile = vlcZip
        val archiveName = "vlc-$vlcVersion-win64.zip"
        val attempts = 3
        val connectTimeoutMs = 30_000
        val readTimeoutMs = 120_000
        val retryBackoffMs = 5_000L
        val mirrors = listOf(
            "https://download.videolan.org/pub/videolan/vlc/$vlcVersion/win64/$archiveName",
            "https://get.videolan.org/vlc/$vlcVersion/win64/$archiveName"
        )
        outputs.file(zipFile)
        doLast {
            val target = zipFile.get().asFile
            if (target.length() > 0) return@doLast
            target.parentFile.mkdirs()

            var lastFailure: Exception? = null
            repeat(attempts) { attempt ->
                for (mirror in mirrors) {
                    try {
                        val connection = URI(mirror).toURL().openConnection().apply {
                            connectTimeout = connectTimeoutMs
                            readTimeout = readTimeoutMs
                        }
                        connection.getInputStream().use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (target.length() > 0) return@doLast
                    } catch (e: Exception) {
                        lastFailure = e
                        logger.warn("VLC download from $mirror failed: ${e.message}")
                        target.delete()
                    }
                }
                if (attempt < attempts - 1) {
                    Thread.sleep((attempt + 1) * retryBackoffMs)
                }
            }
            throw GradleException("Could not download $archiveName from any mirror", lastFailure)
        }
    }

    val prepareVlcNatives = tasks.register<Copy>("prepareVlcNatives") {
        description = "Unpacks the VLC libraries the inline player loads"
        group = "build"
        dependsOn(downloadVlc)
        from(zipTree(vlcZip)) {
            include("vlc-$vlcVersion/libvlc.dll")
            include("vlc-$vlcVersion/libvlccore.dll")
            include("vlc-$vlcVersion/plugins/**")
            exclude("vlc-$vlcVersion/plugins/gui/**")
            exclude("vlc-$vlcVersion/plugins/lua/**")
            eachFile { relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray()) }
            includeEmptyDirs = false
        }
        into(layout.buildDirectory.dir("appResources/windows-x64/vlc"))
    }

    tasks.matching {
        it.name in setOf(
            "run",
            "hotRun",
            "packageMsi",
            "packageDeb",
            "packageDmg",
            "createDistributable",
            "packageDistributionForCurrentOS",
            "test"
        ) || it.name.startsWith("prepareAppResources")
    }.configureEach { dependsOn(prepareVlcNatives) }
}

// Phase 5 (Option A): the libmpv engine. The bundled payload is the same
// shinchiro dev build the P1 probe measured on Pranto's PC
// (mpv-dev-x86_64-20261209, non-v3) — only libmpv-2.dll is needed; the P1
// harness proved it runs standalone. Windows-only, like the VLC payload
// above. The dev archive is a .7z, so extraction shells out to 7-Zip
// (present on the GitHub Windows runners and on Pranto's PC).
if (System.getProperty("os.name").lowercase().contains("win")) {
    val mpvRelease = "20261209"
    val mpvArchiveName = "mpv-dev-x86_64-20261209-git-afd386480c.7z"
    val mpvArchive = layout.buildDirectory.file("mpv/$mpvArchiveName")
    val mpvOutDir = layout.buildDirectory.dir("appResources/windows-x64/mpv")

    val downloadMpv = tasks.register("downloadMpv") {
        description = "Downloads the shinchiro libmpv dev archive for bundling"
        group = "build"
        val archiveFile = mpvArchive
        val attempts = 3
        val connectTimeoutMs = 30_000
        val readTimeoutMs = 120_000
        val retryBackoffMs = 5_000L
        val url = "https://github.com/shinchiro/mpv-winbuild-cmake/releases/download/$mpvRelease/$mpvArchiveName"
        outputs.file(archiveFile)
        doLast {
            val target = archiveFile.get().asFile
            if (target.length() > 0) return@doLast
            target.parentFile.mkdirs()
            var lastFailure: Exception? = null
            repeat(attempts) { attempt ->
                try {
                    val connection = URI(url).toURL().openConnection().apply {
                        connectTimeout = connectTimeoutMs
                        readTimeout = readTimeoutMs
                    }
                    connection.getInputStream().use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (target.length() > 0) return@doLast
                } catch (e: Exception) {
                    lastFailure = e
                    logger.warn("libmpv download failed: ${e.message}")
                    target.delete()
                }
                if (attempt < attempts - 1) {
                    Thread.sleep((attempt + 1) * retryBackoffMs)
                }
            }
            throw GradleException("Could not download $mpvArchiveName", lastFailure)
        }
    }

    val prepareMpvNatives = tasks.register("prepareMpvNatives") {
        description = "Extracts libmpv-2.dll from the shinchiro archive into the app resources"
        group = "build"
        dependsOn(downloadMpv)
        notCompatibleWithConfigurationCache("runs 7z from a doLast closure")
        val archive = mpvArchive
        val outDir = mpvOutDir
        inputs.file(archive)
        outputs.dir(outDir)
        doLast {
            val out = outDir.get().asFile
            out.mkdirs()
            val dll = File(out, "libmpv-2.dll")
            if (dll.exists() && dll.length() > 0) return@doLast
            val sevenZip = listOf("7z", "7za", "C:\\Program Files\\7-Zip\\7z.exe")
                .firstOrNull { candidate ->
                    runCatching {
                        ProcessBuilder(candidate, "--help").start().waitFor() == 0
                    }.getOrDefault(false)
                }
                ?: throw GradleException(
                    "7-Zip is required to unpack $mpvArchiveName but was not found on PATH"
                )
            val exit = ProcessBuilder(
                sevenZip, "x", "-y",
                archive.get().asFile.absolutePath,
                "libmpv-2.dll",
                "-o${out.absolutePath}"
            ).inheritIO().start().waitFor()
            check(exit == 0 && dll.exists()) { "7z extraction of libmpv-2.dll failed (exit $exit)" }
        }
    }

    // The built-in Anime4K presets (spec Part 6.1 Custom Filters): the
    // bloc97 Anime4K v4.0.1 release zip carries the .glsl files; the four
    // the player's presets name are bundled into mpv/shaders. FSR and any
    // user shaders resolve from the user's own shaders folder instead.
    val anime4kZip = layout.buildDirectory.file("mpv/Anime4K_v4.0.zip")
    val downloadAnime4k = tasks.register("downloadAnime4k") {
        description = "Downloads the Anime4K shader release for bundling"
        group = "build"
        val archiveFile = anime4kZip
        val url = "https://github.com/bloc97/Anime4K/releases/download/v4.0.1/Anime4K_v4.0.zip"
        outputs.file(archiveFile)
        doLast {
            val target = archiveFile.get().asFile
            if (target.length() > 0) return@doLast
            target.parentFile.mkdirs()
            runCatching {
                val connection = URI(url).toURL().openConnection().apply {
                    connectTimeout = 30_000
                    readTimeout = 120_000
                }
                connection.getInputStream().use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }.onFailure {
                // Shaders are an enhancement: a failed download must not
                // fail the build — the presets then report themselves
                // not installed in the player's Custom Filters tab.
                logger.warn("Anime4K download failed: ${it.message}")
                target.delete()
            }
        }
    }

    val prepareAnimeShaders = tasks.register<Copy>("prepareAnimeShaders") {
        description = "Unpacks the bundled Anime4K preset shaders"
        group = "build"
        dependsOn(downloadAnime4k)
        onlyIf { anime4kZip.get().asFile.length() > 0 }
        from(zipTree(anime4kZip)) {
            include("**/Anime4K_Restore_CNN_M.glsl")
            include("**/Anime4K_Restore_CNN_VL.glsl")
            include("**/Anime4K_Upscale_CNN_x2_M.glsl")
            include("**/Anime4K_Upscale_CNN_x2_VL.glsl")
            eachFile { relativePath = RelativePath(true, name) }
            includeEmptyDirs = false
        }
        into(layout.buildDirectory.dir("appResources/windows-x64/mpv/shaders"))
    }

    tasks.matching {
        it.name in setOf(
            "run",
            "hotRun",
            "packageMsi",
            "packageDeb",
            "packageDmg",
            "createDistributable",
            "packageDistributionForCurrentOS",
            "test"
        ) || it.name.startsWith("prepareAppResources")
    }.configureEach { dependsOn(prepareMpvNatives, prepareAnimeShaders) }
}

// Phase 7 (Documents): the PDFium engine. Pinned to the bblanchon
// pdfium-binaries chromium/8193 release — the same build family the P6 probe
// proved on Pranto's PC. One guarded block per host OS, mirroring the VLC /
// mpv payload patterns above: each downloads its platform archive with
// retries and extracts the single native library into
// appResources/<platform>/pdfium, where PdfiumLibrary looks for it.
if (System.getProperty("os.name").lowercase().contains("win")) {
    val pdfiumArchiveName = "pdfium-win-x64.tgz"
    val pdfiumArchive = layout.buildDirectory.file("pdfium/$pdfiumArchiveName")

    val downloadPdfium = tasks.register("downloadPdfium") {
        description = "Downloads the PDFium natives archive for bundling"
        group = "build"
        val archiveFile = pdfiumArchive
        val attempts = 3
        val connectTimeoutMs = 30_000
        val readTimeoutMs = 120_000
        val retryBackoffMs = 5_000L
        val url = "https://github.com/bblanchon/pdfium-binaries/releases/download/chromium/8193/$pdfiumArchiveName"
        outputs.file(archiveFile)
        doLast {
            val target = archiveFile.get().asFile
            if (target.length() > 0) return@doLast
            target.parentFile.mkdirs()
            var lastFailure: Exception? = null
            repeat(attempts) { attempt ->
                try {
                    val connection = URI(url).toURL().openConnection().apply {
                        connectTimeout = connectTimeoutMs
                        readTimeout = readTimeoutMs
                    }
                    connection.getInputStream().use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (target.length() > 0) return@doLast
                } catch (e: Exception) {
                    lastFailure = e
                    logger.warn("PDFium download failed: ${e.message}")
                    target.delete()
                }
                if (attempt < attempts - 1) {
                    Thread.sleep((attempt + 1) * retryBackoffMs)
                }
            }
            throw GradleException("Could not download $pdfiumArchiveName", lastFailure)
        }
    }

    val preparePdfiumNatives = tasks.register<Copy>("preparePdfiumNatives") {
        description = "Extracts pdfium.dll from the PDFium archive into the app resources"
        group = "build"
        dependsOn(downloadPdfium)
        from(tarTree(pdfiumArchive)) {
            include("bin/pdfium.dll")
            eachFile { relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray()) }
            includeEmptyDirs = false
        }
        into(layout.buildDirectory.dir("appResources/windows-x64/pdfium"))
    }

    tasks.matching {
        it.name in setOf(
            "run",
            "hotRun",
            "packageMsi",
            "packageDeb",
            "packageDmg",
            "createDistributable",
            "packageDistributionForCurrentOS",
            "test"
        ) || it.name.startsWith("prepareAppResources")
    }.configureEach { dependsOn(preparePdfiumNatives) }
}

if (System.getProperty("os.name").lowercase().contains("linux")) {
    val pdfiumArchiveName = "pdfium-linux-x64.tgz"
    val pdfiumArchive = layout.buildDirectory.file("pdfium/$pdfiumArchiveName")

    val downloadPdfium = tasks.register("downloadPdfium") {
        description = "Downloads the PDFium natives archive for bundling"
        group = "build"
        val archiveFile = pdfiumArchive
        val attempts = 3
        val connectTimeoutMs = 30_000
        val readTimeoutMs = 120_000
        val retryBackoffMs = 5_000L
        val url = "https://github.com/bblanchon/pdfium-binaries/releases/download/chromium/8193/$pdfiumArchiveName"
        outputs.file(archiveFile)
        doLast {
            val target = archiveFile.get().asFile
            if (target.length() > 0) return@doLast
            target.parentFile.mkdirs()
            var lastFailure: Exception? = null
            repeat(attempts) { attempt ->
                try {
                    val connection = URI(url).toURL().openConnection().apply {
                        connectTimeout = connectTimeoutMs
                        readTimeout = readTimeoutMs
                    }
                    connection.getInputStream().use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (target.length() > 0) return@doLast
                } catch (e: Exception) {
                    lastFailure = e
                    logger.warn("PDFium download failed: ${e.message}")
                    target.delete()
                }
                if (attempt < attempts - 1) {
                    Thread.sleep((attempt + 1) * retryBackoffMs)
                }
            }
            throw GradleException("Could not download $pdfiumArchiveName", lastFailure)
        }
    }

    val preparePdfiumNatives = tasks.register<Copy>("preparePdfiumNatives") {
        description = "Extracts libpdfium.so from the PDFium archive into the app resources"
        group = "build"
        dependsOn(downloadPdfium)
        from(tarTree(pdfiumArchive)) {
            include("lib/libpdfium.so")
            eachFile { relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray()) }
            includeEmptyDirs = false
        }
        into(layout.buildDirectory.dir("appResources/linux-x64/pdfium"))
    }

    tasks.matching {
        it.name in setOf(
            "run",
            "hotRun",
            "packageMsi",
            "packageDeb",
            "packageDmg",
            "createDistributable",
            "packageDistributionForCurrentOS",
            "test"
        ) || it.name.startsWith("prepareAppResources")
    }.configureEach { dependsOn(preparePdfiumNatives) }
}

if (System.getProperty("os.name").lowercase().contains("mac")) {
    val pdfiumArchiveName = "pdfium-mac-univ.tgz"
    val pdfiumArchive = layout.buildDirectory.file("pdfium/$pdfiumArchiveName")

    val downloadPdfium = tasks.register("downloadPdfium") {
        description = "Downloads the PDFium natives archive for bundling"
        group = "build"
        val archiveFile = pdfiumArchive
        val attempts = 3
        val connectTimeoutMs = 30_000
        val readTimeoutMs = 120_000
        val retryBackoffMs = 5_000L
        val url = "https://github.com/bblanchon/pdfium-binaries/releases/download/chromium/8193/$pdfiumArchiveName"
        outputs.file(archiveFile)
        doLast {
            val target = archiveFile.get().asFile
            if (target.length() > 0) return@doLast
            target.parentFile.mkdirs()
            var lastFailure: Exception? = null
            repeat(attempts) { attempt ->
                try {
                    val connection = URI(url).toURL().openConnection().apply {
                        connectTimeout = connectTimeoutMs
                        readTimeout = readTimeoutMs
                    }
                    connection.getInputStream().use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (target.length() > 0) return@doLast
                } catch (e: Exception) {
                    lastFailure = e
                    logger.warn("PDFium download failed: ${e.message}")
                    target.delete()
                }
                if (attempt < attempts - 1) {
                    Thread.sleep((attempt + 1) * retryBackoffMs)
                }
            }
            throw GradleException("Could not download $pdfiumArchiveName", lastFailure)
        }
    }

    val preparePdfiumNatives = tasks.register<Copy>("preparePdfiumNatives") {
        description = "Extracts libpdfium.dylib from the PDFium archive into the app resources"
        group = "build"
        dependsOn(downloadPdfium)
        from(tarTree(pdfiumArchive)) {
            include("lib/libpdfium.dylib")
            eachFile { relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray()) }
            includeEmptyDirs = false
        }
        into(layout.buildDirectory.dir("appResources/macos-univ/pdfium"))
    }

    tasks.matching {
        it.name in setOf(
            "run",
            "hotRun",
            "packageMsi",
            "packageDeb",
            "packageDmg",
            "createDistributable",
            "packageDistributionForCurrentOS",
            "test"
        ) || it.name.startsWith("prepareAppResources")
    }.configureEach { dependsOn(preparePdfiumNatives) }
}

if (System.getProperty("os.name").lowercase().contains("mac")) {
    val vlcVersion = "3.0.21"
    val vlcDmg = layout.buildDirectory.file("vlc/vlc-$vlcVersion-arm64.dmg")

    val downloadVlcMac = tasks.register("downloadVlcMac") {
        description = "Downloads the VLC disk image for bundling"
        group = "build"
        val target = vlcDmg
        val archiveName = "vlc-$vlcVersion-arm64.dmg"
        val attempts = 3
        val connectTimeoutMs = 30_000
        val readTimeoutMs = 120_000
        val retryBackoffMs = 5_000L
        val mirrors = listOf(
            "https://download.videolan.org/pub/videolan/vlc/$vlcVersion/macosx/$archiveName",
            "https://get.videolan.org/vlc/$vlcVersion/macosx/$archiveName"
        )
        outputs.file(target)
        doLast {
            val file = target.get().asFile
            if (file.length() > 0) return@doLast
            file.parentFile.mkdirs()

            var lastFailure: Exception? = null
            repeat(attempts) { attempt ->
                for (mirror in mirrors) {
                    try {
                        val connection = URI(mirror).toURL().openConnection().apply {
                            connectTimeout = connectTimeoutMs
                            readTimeout = readTimeoutMs
                        }
                        connection.getInputStream().use { input ->
                            file.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (file.length() > 0) return@doLast
                    } catch (e: Exception) {
                        lastFailure = e
                        logger.warn("VLC download from $mirror failed: ${e.message}")
                        file.delete()
                    }
                }
                if (attempt < attempts - 1) {
                    Thread.sleep((attempt + 1) * retryBackoffMs)
                }
            }
            throw GradleException("Could not download $archiveName from any mirror", lastFailure)
        }
    }

    val prepareVlcNativesMac = tasks.register("prepareVlcNativesMac") {
        description = "Unpacks the VLC libraries the inline player loads"
        group = "build"
        dependsOn(downloadVlcMac)
        notCompatibleWithConfigurationCache("runs hdiutil from a doLast closure")
        val dmg = vlcDmg
        val outDir = layout.buildDirectory.dir("appResources/macos-arm64/vlc")
        val mountDir = layout.buildDirectory.dir("vlc/mount")
        inputs.file(dmg)
        outputs.dir(outDir)
        doLast {
            val out = outDir.get().asFile
            val mount = mountDir.get().asFile
            out.deleteRecursively()
            out.mkdirs()
            mount.deleteRecursively()
            mount.mkdirs()

            providers.exec {
                commandLine(
                    "hdiutil", "attach", dmg.get().asFile.absolutePath,
                    "-nobrowse", "-readonly", "-mountpoint", mount.absolutePath
                )
            }.result.get()
            try {
                val payload = File(mount, "VLC.app/Contents/MacOS")
                check(File(payload, "lib/libvlc.dylib").exists()) {
                    "libvlc.dylib missing from $payload"
                }
                val libraries = File(out, "lib").apply { mkdirs() }
                File(payload, "lib").listFiles()
                    .orEmpty()
                    .filter { it.isFile && it.name.startsWith("libvlc") && it.name.endsWith(".dylib") }
                    .forEach { it.copyTo(File(libraries, it.name), overwrite = true) }

                val pluginRoot = File(payload, "plugins")
                val skipped = listOf("libqt", "liblua", "libskins2")
                pluginRoot.walkTopDown()
                    .filter { it.isFile }
                    .forEach { source ->
                        val relative = source.relativeTo(pluginRoot).invariantSeparatorsPath
                        if (relative.startsWith("gui/") || relative.startsWith("lua/")) return@forEach
                        if (skipped.any { source.name.startsWith(it) }) return@forEach
                        val destination = File(out, "plugins/$relative")
                        destination.parentFile.mkdirs()
                        source.copyTo(destination, overwrite = true)
                    }
            } finally {
                providers.exec {
                    commandLine("hdiutil", "detach", mount.absolutePath, "-quiet")
                }.result.get()
            }
        }
    }

    tasks.matching {
        it.name in setOf(
            "run",
            "hotRun",
            "packageDmg",
            "createDistributable",
            "packageDistributionForCurrentOS",
            "test"
        ) || it.name.startsWith("prepareAppResources")
    }.configureEach { dependsOn(prepareVlcNativesMac) }
}

val debVersion = libs.versions.desktopVersion.get()
    .split(".")
    .let { parts -> (parts + List(3) { "0" }).take(3) }
    .joinToString(".")

// The .deb publishes this in its control metadata, so it must be a real address.
// Override per build with -PdebMaintainer=email@example.com. jpackage renders it
// as "<vendor> <value>", so pass a bare email here.
val debMaintainerValue = providers.gradleProperty("debMaintainer")
    .orElse("mhofficial2020@gmail.com")

val ciBuild = providers.gradleProperty("ciBuild").isPresent

// HTML engine JDK modules (2.1.5). swingwebview is a plain jar (no
// module-info); jdeps on it needs only java.desktop (Swing/AWT host)
// and java.logging. The JavaFX closure modules that existed only
// for the old engine — jdk.jsobject, jdk.xml.dom,
// jdk.unsupported.desktop — are gone with it. Everything else the
// packaged runtime carried stays: java.prefs alone is load-bearing
// for the audio player's preference stores, and shrinking the
// runtime further is not this round's risk to take blind.
// verifyHtmlEnginePackaging checks the webview jar and these modules
// against the jlink list; verifyHtmlEngineRuntime then runs the
// real engine from the packaged runtime image in CI.
val htmlEngineJdkModules = listOf(
    "java.desktop",
    "java.logging"
)

val packagedJdkModules = htmlEngineJdkModules + listOf(
    "java.datatransfer",
    "java.prefs",
    "java.xml",
    "java.net.http",
    "jdk.unsupported",
    "jdk.jfr",
    "java.instrument",
    "jdk.accessibility",
    "java.naming",
    "java.sql",
    "jdk.crypto.ec",
    "jdk.httpserver"
)

compose.desktop {
    application {
        mainClass = "com.drdisagree.teledrive.desktop.MainKt"
        providers.gradleProperty("desktopJavaHome").orNull?.let { javaHome = it }

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            appResourcesRootDir.set(layout.buildDirectory.dir("appResources"))
            // Pranto's separate-install rule (2026-12-09): v2 is its own app,
            // never an upgrade of TeleDrive or of his current Pranto Drive.
            // Distinct package name (install dir + Start menu identity) and a
            // distinct MSI upgrade UUID below keep Windows Installer from
            // treating this as the same product as either of them.
            packageName = if (ciBuild) "Pranto Drive v2 CI" else "Pranto Drive v2"
            packageVersion = libs.versions.desktopVersion.get()
                .split(".")
                .let { parts -> (parts + List(3) { "0" }).take(3) }
                .joinToString(".")
            description = "Private cloud storage on your own Telegram channel"
            // Every JDK module the packaged runtime must carry,
            // including the HTML engine's above. jlink adds each
            // module's own requires transitively, but a module
            // nothing requires is absent unless named here — that
            // absence is what killed HTML in 2.1.1 while full-JDK
            // tests stayed green.
            modules(*packagedJdkModules.toTypedArray())
            vendor = "DrDisagree"
            licenseFile.set(rootProject.file("LICENSE"))

            windows {
                iconFile.set(project.file("icons/PrantoDrive.ico"))
                perUserInstall = true
                menuGroup = "Pranto Drive v2"
                shortcut = true
                dirChooser = true
                // Fresh UUIDs minted for v2 (2026-12-09). Upstream TeleDrive
                // and the current Pranto Drive both use b7e35f74-... (and
                // a24fac52-... for CI); reusing either would make the v2 MSI
                // an "upgrade" of that app instead of a separate install.
                upgradeUuid = if (ciBuild) {
                    "de8d0010-2fe0-4e2e-b351-ced7f6b8f064"
                } else {
                    "566fb676-0074-48b9-86f4-5d45f7700d5f"
                }
            }

            linux {
                iconFile.set(project.file("icons/TeleDrive.png"))
                shortcut = true
                packageName = "pranto-drive-v2"
                appCategory = "Network"
                menuGroup = "Network"
                debMaintainer = debMaintainerValue.get()
            }

            macOS {
                iconFile.set(project.file("icons/TeleDrive.icns"))
                bundleID = "com.drdisagree.teledrive.v2"
            }
        }
    }
}

val DEB_DEPENDS = listOf(
    "libssl3t64",
    "zlib1g",
    "libstdc++6",
    "libgcc-s1",
    "libc6",
    "libvlc5",
    "vlc-plugin-base",
    "vlc-plugin-video-output"
).joinToString(",")

// Compose's packageDeb cannot declare Debian dependencies, so a dedicated task
// repackages the app image produced by createDistributable (which already
// bundles the JVM runtime via jlink) with jpackage and the system libraries the
// TDLight native needs at runtime. jpackage's generated postinst calls
// xdg-desktop-menu under set -e and fails on minimal systems, so the control
// scripts are replaced with versions that degrade to a direct desktop-file
// install when no menu directory exists.
// The app image directory produced by createDistributable is named after
// the packaging packageName (Phase 1 item 9 follow-up: the Linux tasks
// hardcoded the old "TeleDrive" name and broke when the app was renamed).
val v2AppImageDirName = if (ciBuild) "Pranto Drive v2 CI" else "Pranto Drive v2"

val packageDebUser = tasks.register("packageDebUser") {
    description = "Builds an installable .deb with declared system dependencies and a robust postinst via jpackage"
    group = "distribution"
    dependsOn("createDistributable")
    notCompatibleWithConfigurationCache("runs jpackage and dpkg-deb from a doLast closure")
    val appImage = layout.buildDirectory.dir("compose/binaries/main/app/$v2AppImageDirName")
    val destDir = layout.buildDirectory.dir("deb")
    val workDir = layout.buildDirectory.dir("debwork")
    val javaHome = providers.gradleProperty("desktopJavaHome").orNull
    val jpackage = javaHome?.let { File(it, "bin/jpackage") }
        ?: File(System.getProperty("java.home"), "bin/jpackage")
    val debFile = destDir.map { it.file("pranto-drive-v2_${debVersion}_amd64.deb") }
    inputs.dir(appImage)
    outputs.file(debFile)
    doLast {
        providers.exec {
            commandLine(
                jpackage.absolutePath,
                "--type", "deb",
                "--app-image", appImage.get().asFile.absolutePath,
                "--name", v2AppImageDirName,
                "--app-version", debVersion,
                "--vendor", "DrDisagree",
                "--linux-package-name", "pranto-drive-v2",
                "--linux-package-deps", DEB_DEPENDS,
                "--linux-shortcut",
                "--linux-app-category", "Network",
                "--linux-menu-group", "Network",
                "--linux-deb-maintainer", debMaintainerValue.get(),
                "--dest", destDir.get().asFile.absolutePath
            )
        }.result.get()

        val work = workDir.get().asFile
        work.deleteRecursively()
        providers.exec {
            commandLine("dpkg-deb", "-R", debFile.get().asFile.absolutePath, work.absolutePath)
        }.result.get()
        File(work, "DEBIAN/postinst").apply {
            writeText(ROBUST_POSTINST)
            setExecutable(true)
        }
        File(work, "DEBIAN/postrm").apply {
            writeText(ROBUST_POSTRM)
            setExecutable(true)
        }
        providers.exec {
            commandLine("dpkg-deb", "--build", work.absolutePath, debFile.get().asFile.absolutePath)
        }.result.get()
        work.deleteRecursively()
    }
}

val ROBUST_POSTINST = """#!/bin/sh
# postinst script for pranto-drive-v2
set -e
case "${'$'}1" in
    configure)
        desktop="/opt/pranto-drive-v2/lib/pranto-drive-v2-Pranto Drive v2.desktop"
        if [ ! -f "${'$'}desktop" ]; then exit 0; fi
        if xdg-desktop-menu install "${'$'}desktop" 2>/dev/null; then
            :
        else
            mkdir -p /usr/share/applications
            cp "${'$'}desktop" /usr/share/applications/pranto-drive-v2.desktop
        fi
        ;;
    abort-upgrade|abort-remove|abort-deconfigure)
        ;;
    *)
        echo "postinst called with unknown argument \`${'$'}1'" >&2
        exit 1
        ;;
esac
exit 0
"""

val ROBUST_POSTRM = """#!/bin/sh
# postrm script for pranto-drive-v2
set -e
case "${'$'}1" in
    remove|purge)
        rm -f /usr/share/applications/pranto-drive-v2.desktop
        xdg-desktop-menu uninstall "/opt/pranto-drive-v2/lib/pranto-drive-v2-Pranto Drive v2.desktop" 2>/dev/null || true
        ;;
    upgrade|failed-upgrade|abort-install|abort-upgrade|disappear)
        ;;
    *)
        echo "postrm called with unknown argument \`${'$'}1'" >&2
        exit 1
        ;;
esac
exit 0
"""

val appImageTool = providers.gradleProperty("appimagetool").orElse("appimagetool")
val linuxDeployTool = providers.gradleProperty("linuxdeploy").orElse("linuxdeploy")

val packageAppImage = tasks.register("packageAppImage") {
    description = "Builds a portable x86_64 AppImage with libVLC bundled, using linuxdeploy and appimagetool"
    group = "distribution"
    dependsOn("createDistributable")
    val appImage = layout.buildDirectory.dir("compose/binaries/main/app/$v2AppImageDirName").map { it.asFile }
    val packaging = layout.projectDirectory.dir("packaging/linux")
    val script = packaging.file("build-appimage.sh").asFile
    val icon = layout.projectDirectory.file("icons/TeleDrive.png").asFile
    val output = layout.buildDirectory.file("appimage/PrantoDriveV2-${debVersion}-x86_64.AppImage").map { it.asFile }
    val tools = mapOf("APPIMAGETOOL" to appImageTool, "LINUXDEPLOY" to linuxDeployTool)
    inputs.dir(appImage)
    inputs.dir(packaging)
    inputs.file(icon)
    outputs.file(output)
    doLast {
        val process = ProcessBuilder(
            "sh", script.absolutePath, appImage.get().absolutePath, icon.absolutePath,
            output.get().absolutePath
        ).inheritIO()
        tools.forEach { (name, path) -> process.environment()[name] = path.get() }
        val exitCode = process.start().waitFor()
        check(exitCode == 0) { "build-appimage.sh failed with exit code $exitCode" }
    }
}

// Archive tests that load the SevenZipJBinding natives run in
// their own JVM. That .so exports ~9,700 C++ symbols from its
// statically linked runtime; on Linux, once it is loaded, the
// first Skia ColorFilter class-init in the same process
// segfaults in libstdc++ (hs_err: ColorFilter.<clinit> ->
// _nGetLuma, CI 2026-12-24 — the Linux suite died at 374 of
// 995 tests and never reached the rest). In the real app the
// UI's icons initialise ColorFilter long before any archive
// opens; in the test JVM the archive classes sort first.
// Windows/macOS symbol scoping hides this, so only Linux CI
// crashed. :desktop:test depends on this task, so the usual
// command still runs every test, in two JVMs.
// The whole archive package: any of its tests may open an
// archive and load the binding (ArchiveExtractionQueueTest
// extracts a password.7z fixture), so a class list would rot.
val archiveNativeTestClasses = listOf(
    "com.drdisagree.teledrive.desktop.archive.*",
    "com.drdisagree.teledrive.desktop.ui.ArchiveWhole212Test",
    "com.drdisagree.teledrive.desktop.ui.SliceCImageArchive217Test"
)
val archiveNativeTest = tasks.register<Test>("archiveNativeTest") {
    description = "Archive tests that load SevenZipJBinding natives, isolated JVM"
    group = "verification"
    val testSourceSet = project.extensions
        .getByType<org.gradle.api.tasks.SourceSetContainer>()["test"]
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath
    filter {
        archiveNativeTestClasses.forEach { includeTestsMatching(it) }
        // A --tests filter aimed at the main suite reaches this
        // task too and matches nothing here; that is not a failure.
        isFailOnNoMatchingTests = false
    }
    reports {
        html.outputLocation.set(
            layout.buildDirectory.dir("reports/tests/archiveNativeTest")
        )
        junitXml.outputLocation.set(
            layout.buildDirectory.dir("test-results/archiveNativeTest")
        )
    }
}
tasks.named<Test>("test") {
    dependsOn(archiveNativeTest)
    filter {
        archiveNativeTestClasses.forEach { excludeTestsMatching(it) }
    }
}

tasks.withType<Test>().configureEach {
    // Headless CI has no GPU/audio stack; native libmpv load wedges there.
    systemProperty("teledrive.disableMpv", "true")
    // 2.1.18 chrome render proof PNGs (Chrome2118RenderTest)
    // always land here so CI can upload them as screenshots.
    systemProperty(
        "chrome2118.proofDir",
        layout.buildDirectory.dir("chrome2118-proof")
            .get().asFile.absolutePath
    )
    // PDFium natives for the render tests (2026-12-24): the
    // render test used to skip by construction because the
    // natives were only wired to run/package tasks and the
    // resources dir was never set in the test JVM. preparePdfiumNatives
    // now also runs before test (above), and this points
    // PdfiumLibrary at the extracted native, so the viewer
    // render proof actually executes in CI and locally.
    val osName = System.getProperty("os.name").lowercase()
    val pdfiumPlatform = when {
        osName.contains("win") -> "windows-x64"
        osName.contains("mac") -> "macos-univ"
        else -> "linux-x64"
    }
    systemProperty(
        "compose.application.resources.dir",
        layout.buildDirectory
            .dir("appResources/$pdfiumPlatform")
            .get().asFile.absolutePath
    )
    // Fail-not-skip switch for CI, mirroring
    // TELEDRIVE_HTML_ENGINE_REQUIRED for the HTML engine.
    environment(
        "TELEDRIVE_PDFIUM_REQUIRED",
        System.getenv("TELEDRIVE_PDFIUM_REQUIRED") ?: ""
    )
}

// Packaging gate for the HTML engine, layer 1 of 2 (static closure).
// HTML failed three rounds on JavaFX packaging, each time green in
// CI: empty stub jars (2.1.0), then JDK modules missing from the
// jlink image (2.1.1). The 2.1.5 engine is the system Chromium
// (WebView2) through one swingwebview jar, so the closure is small
// enough to check exactly:
//   - the webview jar is on the runtime classpath Compose copies
//     into the app image, at the catalog version, and really
//     contains the component class and the Windows native
//     (windows_64/webview.dll) the WebView2 host lives in;
//   - no JavaFX jar has crept back onto the classpath;
//   - the JDK modules the engine needs (java.desktop, java.logging)
//     are named in packagedJdkModules for jlink.
// Wired into createDistributable so no MSI/DEB/DMG/AppImage can be
// packaged without the engine again. Layer 2,
// verifyHtmlEngineRuntime below, runs the engine for real from the
// packaged runtime image; CI runs it on every OS job.
val verifyHtmlEnginePackaging = tasks.register("verifyHtmlEnginePackaging") {
    description = "Fails packaging if the webview jar, its Windows native, or its JDK modules are missing"
    group = "verification"
    val runtimeClasspath = configurations.named("runtimeClasspath")
    inputs.files(runtimeClasspath)
    inputs.property("packagedJdkModules", packagedJdkModules.joinToString(","))
    val version = libs.versions.swingWebview.get()
    val declaredModules = packagedJdkModules
    val engineModules = htmlEngineJdkModules
    doLast {
        // inputs.files, not the captured configuration provider:
        // configuration cache cannot restore a
        // NamedDomainObjectProvider captured by a doLast closure
        // (it came back null and packaging failed on CI), while
        // declared task inputs are restored exactly.
        val jars = inputs.files.files.filter { it.extension == "jar" }
        val problems = mutableListOf<String>()
        val expectedName = "webview-$version.jar"
        val jar = jars.firstOrNull { it.name == expectedName }
        if (jar == null) {
            problems += "$expectedName is not on the runtime classpath " +
                "(found: ${jars.filter { it.name.startsWith("webview") }.map { it.name }})"
        } else {
            ZipFile(jar).use { zip ->
                listOf(
                    "ca/weblite/webview/swing/WebViewComponent.class",
                    "windows_64/webview.dll"
                ).forEach { entry ->
                    if (zip.getEntry(entry) == null) {
                        problems += "$expectedName does not contain $entry"
                    }
                }
            }
        }
        jars.filter { it.name.startsWith("javafx-") }.forEach { stray ->
            problems += "${stray.name} is back on the runtime classpath; " +
                "the HTML engine is WebView2 since 2.1.5, JavaFX must stay out"
        }
        engineModules.forEach { module ->
            if (module !in declaredModules) {
                problems += "JDK module $module is required by the HTML " +
                    "engine but is not in packagedJdkModules, so the " +
                    "packaged runtime would not contain it"
            }
        }
        check(problems.isEmpty()) {
            "HTML engine packaging is broken; the packaged app would fail to " +
                "start the engine on the user's PC:\n" + problems.joinToString("\n")
        }
        logger.lifecycle(
            "HTML engine closure verified: $expectedName with Windows " +
                "native, JDK modules ${engineModules.joinToString(", ")}"
        )
    }
}

// Packaging gate for the HTML engine, layer 2 of 2 (real render from
// the packaged runtime). Builds the distributable, then runs
// HtmlEngineSelfTest with the app image's own java binary and the app
// image's own jars — the exact runtime and classpath Pranto's PC
// gets, not the full JDK the tests run on. The self-test embeds the
// real component in a window, loads a scripted, styled page in the
// system Chromium (WebView2 on the Windows runner), and asserts the
// script mutated the counter, the style computed, CSS zoom applied,
// and a web navigation was handed out of the viewer. A missing jar
// or a dead engine fails this task with the stage named in the
// output.
//
// Needs a display and the system engine: the Windows and macOS CI
// jobs have both; the Linux CI job runs it under xvfb-run with
// WebKitGTK installed. It is therefore not wired into
// createDistributable (packaging on a headless box must still work —
// layer 1 above guards that path), but every CI packaging job runs
// it explicitly after packaging, so no installer is published from a
// runtime that has not rendered a page.
val verifyHtmlEngineRuntime = tasks.register("verifyHtmlEngineRuntime") {
    description = "Runs the HTML engine from the packaged runtime image and asserts a scripted page renders"
    group = "verification"
    dependsOn("createDistributable")
    notCompatibleWithConfigurationCache("locates the packaged runtime layout and runs it")
    val appImageName = v2AppImageDirName
    val buildDirPath = layout.buildDirectory.get().asFile.absolutePath
    val version = libs.versions.swingWebview.get()
    val engineModules = htmlEngineJdkModules
    val allPackagedModules = packagedJdkModules
    doLast {
        val appParent = File(buildDirPath, "compose/binaries/main/app")
        val appRoot = listOf(
            File(appParent, appImageName),
            File(appParent, "$appImageName.app")
        ).firstOrNull { it.isDirectory }
            ?: error(
                "Packaged app image not found under $appParent " +
                    "(looked for $appImageName and $appImageName.app)"
            )
        // jpackage strips the java launcher from some app images, so
        // search the app image first, then the runtime image the
        // distributable was built from (same jlink output, launcher
        // intact) — either way it is the packaged runtime, not the
        // build JDK.
        val javaNames = setOf("java.exe", "java")
        fun findJava(root: File): File? =
            root.walkTopDown()
                .firstOrNull { it.isFile && it.name in javaNames && it.parentFile?.name == "bin" }
        var javaBin = findJava(appRoot)
            ?: File(buildDirPath, "compose").walkTopDown()
                .filter { it.isFile && it.name in javaNames && it.parentFile?.name == "bin" }
                .firstOrNull()
        if (javaBin == null) {
            // jpackage strips the java launcher from the app image and
            // Compose cleans its runtime image, so rebuild the exact
            // packaged runtime with jlink from the same declared
            // module list the distributable used, then run the gate
            // on that image with the packaged jars. Same modules,
            // same jars — a missing engine module still dies here.
            val jdkHome = File(System.getProperty("java.home"))
            val jlink = listOf("jlink.exe", "jlink")
                .map { File(jdkHome, "bin/$it") }.firstOrNull { it.isFile }
                ?: error("jlink not found under $jdkHome; cannot rebuild packaged runtime")
            val imageDir = File(buildDirPath, "html-engine-gate-runtime")
            imageDir.deleteRecursively()
            val jlinkProcess = ProcessBuilder(
                jlink.absolutePath,
                "--add-modules", allPackagedModules.joinToString(","),
                "--output", imageDir.absolutePath,
                "--strip-debug", "--no-header-files", "--no-man-pages"
            ).redirectErrorStream(true).start()
            val jlinkOutput = jlinkProcess.inputStream.readBytes().decodeToString()
            check(jlinkProcess.waitFor() == 0) {
                "jlink of the packaged module list failed:\n$jlinkOutput"
            }
            javaBin = findJava(imageDir)
                ?: error("jlink image has no java launcher under $imageDir")
            logger.lifecycle(
                "HTML gate: app image launcher stripped; rebuilt packaged " +
                    "runtime with jlink from declared modules"
            )
        }
        val jarsDir = listOf("app", "lib/app", "Contents/app")
            .map { File(appRoot, it) }
            .firstOrNull { dir ->
                dir.isDirectory &&
                    dir.listFiles().orEmpty().any { it.extension == "jar" }
            }
            ?: error("Packaged app jars not found under $appRoot")
        val packagedJars = jarsDir.listFiles().orEmpty().map { it.name }
        // Compose hash-suffixes packaged jar names
        // (webview-1.16.0-<hash>.jar), so match by prefix.
        val expected = "webview-$version"
        check(packagedJars.any { it.startsWith("$expected-") || it == "$expected.jar" }) {
            "$expected*.jar is not in the packaged app image ($jarsDir); " +
                "found webview jars: ${packagedJars.filter { it.startsWith("webview") }}"
        }
        check(packagedJars.none { it.startsWith("javafx-") }) {
            "JavaFX jars are back in the packaged app image: " +
                packagedJars.filter { it.startsWith("javafx-") }
        }

        fun runPackaged(vararg args: String): Pair<Int, String> {
            val outputFile = File.createTempFile("html-engine-gate", ".log")
            try {
                val process = ProcessBuilder(listOf(javaBin.absolutePath) + args)
                    .redirectErrorStream(true)
                    .redirectOutput(outputFile)
                    .start()
                if (!process.waitFor(120, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    error(
                        "Packaged HTML engine did not finish in 120s. " +
                            "Output:\n${outputFile.readText()}"
                    )
                }
                return process.exitValue() to outputFile.readText()
            } finally {
                outputFile.delete()
            }
        }

        val (listExit, moduleList) = runPackaged("--list-modules")
        check(listExit == 0) { "Packaged runtime --list-modules failed:\n$moduleList" }
        val listedModules = moduleList.lineSequence()
            .map { it.substringBefore('@').trim() }
            .toSet()
        val missingModules = engineModules.filter { it !in listedModules }
        check(missingModules.isEmpty()) {
            "Packaged runtime is missing HTML engine JDK modules " +
                "$missingModules. Runtime modules:\n$moduleList"
        }

        val (exit, output) = runPackaged(
            "-cp", jarsDir.absolutePath + File.separator + "*",
            "com.drdisagree.teledrive.desktop.documents.HtmlEngineSelfTest"
        )
        logger.lifecycle(output.trim())
        check(exit == 0 && "HTML_ENGINE_OK" in output && "count=3" in output) {
            "HTML engine did not render a scripted page from the " +
                "packaged runtime (exit $exit). Output:\n$output"
        }
    }
}

tasks.matching {
    it.name in setOf(
        "createDistributable",
        "packageMsi",
        "packageDeb",
        "packageDmg",
        "packageDistributionForCurrentOS"
    )
}.configureEach { dependsOn(verifyHtmlEnginePackaging) }
