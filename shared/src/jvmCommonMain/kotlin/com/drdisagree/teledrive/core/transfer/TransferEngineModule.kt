package com.drdisagree.teledrive.core.transfer

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val transferEngineModule = module {
    singleOf(::ApkIconUploader)
    singleOf(::PartUploader)
    singleOf(::PartDownloader)
    singleOf(::TransferExecutor) bind TransferRunner::class
    singleOf(::TransferQueueDrainer)
}
