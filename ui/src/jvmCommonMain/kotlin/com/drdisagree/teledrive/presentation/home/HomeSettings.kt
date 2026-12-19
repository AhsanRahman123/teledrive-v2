package com.drdisagree.teledrive.presentation.home

import com.drdisagree.teledrive.domain.model.UserPreferences

internal data class HomeSettings(
    val prefs: UserPreferences,
    val syncing: Boolean,
    val charging: Boolean
)
