package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * vc254: tick many folders for one upload batch. Selection survives
 * navigation inside the picker; an empty result means cancelled.
 * Platforms without it provide null and the single-folder picker is used.
 */
fun interface MultiFolderPicker {
    fun pickMultiple(onPicked: (List<String>) -> Unit)
}

val LocalMultiFolderPicker = staticCompositionLocalOf<MultiFolderPicker?> { null }
val LocalInAppMultiFolderPicker = staticCompositionLocalOf<MultiFolderPicker?> { null }
val LocalNativeMultiFolderPicker = staticCompositionLocalOf<MultiFolderPicker?> { null }
