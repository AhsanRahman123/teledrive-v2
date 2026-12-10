package com.drdisagree.teledrive.desktop.di

import com.drdisagree.teledrive.core.files.AppStoragePaths
import java.io.File
import java.nio.file.Files
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * Proof gate for the 2026-12-10 viewer-open crash: opening any file died with
 * "Could not create instance for ArchiveExtractionQueue" because
 * `singleOf(::ArchiveExtractionQueue)` made Koin resolve its default-valued
 * CoroutineScope parameter from the graph, where no such binding exists.
 * `Module.verify()` treats default-valued parameters as optional, so it did
 * not catch this. This test actually INSTANTIATES every type the UI injects
 * (viewer-open paths included) from the real desktop graph.
 */
class DesktopGraphInstantiationTest {

    @Test
    fun everyInjectedTypeInstantiatesFromRealGraph() {
        val root = Files.createTempDirectory("teledrive-graph-test").toFile()
        val fakePaths = object : AppStoragePaths {
            override val filesDir: File = File(root, "files").apply { mkdirs() }
            override val cacheDir: File = File(root, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val koin = startKoin {
            allowOverride(true)
            modules(
                desktopModule,
                module { single<AppStoragePaths> { fakePaths } }
            )
        }.koin
        try {
            val failures = mutableListOf<String>()
            for (name in INJECTED_TYPES) {
                try {
                    val type = Class.forName(name).kotlin
                    val instance = koin.get<Any>(type)
                    check(instance != null) { "null instance" }
                } catch (t: Throwable) {
                    failures += "$name -> ${t.javaClass.simpleName}: ${t.message}"
                }
            }
            check(failures.isEmpty()) {
                "Types that cannot be created from the real desktop graph:\n" +
                    failures.joinToString("\n")
            }
        } finally {
            stopKoin()
            root.deleteRecursively()
        }
    }

    private companion object {
        // Every type injected via koinInject/getKoin().get in desktop + ui,
        // plus the scheduler/repository surface Main touches at startup.
        val INJECTED_TYPES = listOf(
            "com.drdisagree.teledrive.desktop.archive.ArchiveExtractionQueue",
            "com.drdisagree.teledrive.desktop.viewer.ViewerSessionManager",
            "com.drdisagree.teledrive.desktop.viewer.FrameBudgetMonitor",
            "com.drdisagree.teledrive.desktop.media.MediaStreamServer",
            "com.drdisagree.teledrive.desktop.media.ExternalMediaPlayer",
            "com.drdisagree.teledrive.desktop.documents.DocumentStateStore",
            "com.drdisagree.teledrive.presentation.preview.PreviewContentResolver",
            "com.drdisagree.teledrive.presentation.files.FileClipboard",
            "com.drdisagree.teledrive.core.files.AppStoragePaths",
            "com.drdisagree.teledrive.core.files.PendingShare",
            "com.drdisagree.teledrive.core.files.FileImporter",
            "com.drdisagree.teledrive.core.files.LocalCopyDeleter",
            "com.drdisagree.teledrive.core.files.DownloadWriter",
            "com.drdisagree.teledrive.core.crypto.WrappedKeyRepository",
            "com.drdisagree.teledrive.core.crypto.StreamCrypto",
            "com.drdisagree.teledrive.core.media.ThumbnailStore",
            "com.drdisagree.teledrive.core.media.MediaMetadataExtractor",
            "com.drdisagree.teledrive.core.publish.PublishScheduler",
            "com.drdisagree.teledrive.core.permissions.PermissionChecker",
            "com.drdisagree.teledrive.core.network.NetworkMonitor",
            "com.drdisagree.teledrive.core.power.PowerMonitor",
            "com.drdisagree.teledrive.core.transfer.TransferErrorMessages",
            "com.drdisagree.teledrive.core.transfer.BackupSessionTracker",
            "com.drdisagree.teledrive.core.transfer.TransferScheduler",
            "com.drdisagree.teledrive.core.transfer.BackupResumeScheduler",
            "com.drdisagree.teledrive.core.transfer.MaintenanceScheduler",
            "com.drdisagree.teledrive.core.logging.DebugLogController",
            "com.drdisagree.teledrive.core.update.UpdateChecker",
            "com.drdisagree.teledrive.presentation.platform.PlatformCapabilities",
            "com.drdisagree.teledrive.presentation.platform.StandardFolderPaths",
            "com.drdisagree.teledrive.domain.repository.SettingsRepository",
            "com.drdisagree.teledrive.domain.repository.TransferRepository",
            "com.drdisagree.teledrive.domain.repository.FileRepository",
            "com.drdisagree.teledrive.domain.repository.TagRepository",
            "com.drdisagree.teledrive.domain.repository.CacheRepository",
            "com.drdisagree.teledrive.domain.repository.StorageExplorerRepository",
            "com.drdisagree.teledrive.domain.repository.TrashRepository",
            "com.drdisagree.teledrive.domain.repository.DuplicateManagerRepository",
            "com.drdisagree.teledrive.presentation.files.StorageAuditLoader",
            "com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSource",
            "com.drdisagree.teledrive.data.repository.FolderOwnershipRepair",
            "com.drdisagree.teledrive.data.repository.LocalDataWiper",
            "com.drdisagree.teledrive.data.local.database.TeleDriveDatabase"
        )
    }
}
