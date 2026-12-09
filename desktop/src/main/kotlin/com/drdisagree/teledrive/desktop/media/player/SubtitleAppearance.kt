package com.drdisagree.teledrive.desktop.media.player

import java.util.prefs.Preferences

internal const val DEFAULT_SUBTITLE_VERTICAL_POSITION = 0.88f

internal const val EDGE_NONE = 0
internal const val EDGE_OUTLINE = 1
internal const val EDGE_SHADOW = 2
internal const val EDGE_RAISED = 3
internal const val EDGE_DEPRESSED = 4

/**
 * Subtitle appearance (port-list item 4, Phase 5). The data model and the
 * java.util.prefs store are ported from the modified line; the rendering
 * mapping is new — libmpv takes appearance as live properties (see
 * MpvSubtitleProperties), so unlike the libVLC line no instance rebuild or
 * player swap is needed to apply a change: it lands on the running player
 * the moment it is set, for every text subtitle type mpv renders itself.
 * (ASS/SSA tracks keep their script styling unless the user overrides —
 * mpv's own sub-ass-override default; the appearance still governs size
 * and position there.)
 */
internal data class SubtitleAppearance(
    val useSystemDefaults: Boolean = true,
    val fontFamily: String = "Segoe UI",
    val textScale: Float = 1f,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val textOpacity: Float = 1f,
    val backgroundColor: Int = 0xFF000000.toInt(),
    val backgroundOpacity: Float = 0.65f,
    val edgeType: Int = EDGE_OUTLINE,
    val edgeColor: Int = 0xFF000000.toInt(),
    val edgeOpacity: Float = 1f,
    val verticalPosition: Float = DEFAULT_SUBTITLE_VERTICAL_POSITION
) {
    fun normalized(): SubtitleAppearance = copy(
        fontFamily = fontFamily.takeIf(String::isNotBlank) ?: "Segoe UI",
        textScale = textScale.coerceIn(0.5f, 2.5f),
        textOpacity = textOpacity.coerceIn(0f, 1f),
        backgroundOpacity = backgroundOpacity.coerceIn(0f, 1f),
        edgeType = edgeType.coerceIn(EDGE_NONE, EDGE_DEPRESSED),
        edgeOpacity = edgeOpacity.coerceIn(0f, 1f),
        verticalPosition = verticalPosition.coerceIn(0.08f, 0.92f)
    )
}

internal object SubtitleAppearanceStore {
    private val preferences: Preferences by lazy {
        Preferences.userRoot().node("com/drdisagree/teledrive/v2/subtitle-appearance")
    }

    fun load(): SubtitleAppearance = load(preferences)

    internal fun load(source: Preferences): SubtitleAppearance = runCatching {
        SubtitleAppearance(
            useSystemDefaults = source.getBoolean("use_system_defaults", true),
            fontFamily = source.get("font_family", "Segoe UI"),
            textScale = source.getFloat("text_scale", 1f),
            textColor = source.getInt("text_color", 0xFFFFFFFF.toInt()),
            textOpacity = source.getFloat("text_opacity", 1f),
            backgroundColor = source.getInt("background_color", 0xFF000000.toInt()),
            backgroundOpacity = source.getFloat("background_opacity", 0.65f),
            edgeType = source.getInt("edge_type", EDGE_OUTLINE),
            edgeColor = source.getInt("edge_color", 0xFF000000.toInt()),
            edgeOpacity = source.getFloat("edge_opacity", 1f),
            verticalPosition = source.getFloat(
                "vertical_position",
                DEFAULT_SUBTITLE_VERTICAL_POSITION
            )
        ).normalized()
    }.getOrDefault(SubtitleAppearance())

    fun save(appearance: SubtitleAppearance) = save(preferences, appearance)

    internal fun save(target: Preferences, appearance: SubtitleAppearance) {
        val value = appearance.normalized()
        runCatching {
            target.putBoolean("use_system_defaults", value.useSystemDefaults)
            target.put("font_family", value.fontFamily)
            target.putFloat("text_scale", value.textScale)
            target.putInt("text_color", value.textColor)
            target.putFloat("text_opacity", value.textOpacity)
            target.putInt("background_color", value.backgroundColor)
            target.putFloat("background_opacity", value.backgroundOpacity)
            target.putInt("edge_type", value.edgeType)
            target.putInt("edge_color", value.edgeColor)
            target.putFloat("edge_opacity", value.edgeOpacity)
            target.putFloat("vertical_position", value.verticalPosition)
            target.flush()
        }
    }
}

/** The curated font library carried over from the modified line's picker:
 *  families that ship with Windows, so the name always resolves. */
internal val SUBTITLE_FONT_LIBRARY: List<String> = listOf(
    "Arial",
    "Arial Narrow",
    "Calibri",
    "Cambria",
    "Comic Sans MS",
    "Consolas",
    "Courier New",
    "Georgia",
    "Segoe UI",
    "Tahoma",
    "Times New Roman",
    "Trebuchet MS",
    "Verdana"
)
