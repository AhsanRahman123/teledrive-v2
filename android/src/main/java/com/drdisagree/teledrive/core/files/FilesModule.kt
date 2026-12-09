package com.drdisagree.teledrive.core.files

import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val filesModule = module {
    singleOf(::AndroidStoragePaths) bind AppStoragePaths::class
    singleOf(::AndroidDiagnosticsSource) bind DiagnosticsSource::class
    singleOf(::MediaStoreDownloadWriter) bind DownloadWriter::class
    singleOf(::AndroidFileImporter) bind FileImporter::class
    singleOf(::MediaStoreLocalCopyDeleter) bind LocalCopyDeleter::class
    singleOf(::AndroidPendingShare) bind PendingShare::class
}
