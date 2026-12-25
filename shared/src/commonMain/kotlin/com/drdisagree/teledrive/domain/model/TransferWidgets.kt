package com.drdisagree.teledrive.domain.model

/**
 * Transfer-widget family migration (2.1.18 revert).
 *
 * Clean Card / Capsule / Pranto Island are removed; the old
 * stable pair returns (bottom strip / draggable bubble). This
 * file keeps ONLY the decode of the family's saved strings so
 * a 2.1.14-2.1.17 install migrates its choice back onto the
 * legacy preferences instead of losing it. The preference keys
 * themselves stay defined (downgrade / backup safety); after
 * migration the family strings are cleared.
 *
 * Migration rules (same vectors as Android):
 * - Blank family: legacy preferences unchanged.
 * - "NONE" (explicit all-off): master off, hidden cleared,
 *   style/colour/anchor kept.
 * - Otherwise precedence Capsule > Island > Clean Card,
 *   preferring a visible widget; hidden only when every
 *   enabled widget is hidden.
 * - Capsule/Island become the bubble, Clean Card the strip.
 * - Anchor: Clean Card -> (centreX, bottom), Island ->
 *   (centreX, top), Capsule -> (nearer side, centreY); no
 *   saved placement keeps the legacy anchor. The UI clamps
 *   the top anchor below the title chrome, so an Island
 *   migration never lands covering the title.
 * - Colour: the chosen widget's entry becomes a custom ARGB
 *   (preset resolved through the sixteen family presets);
 *   the two-colour fade and face tone are dropped — the old
 *   pair has neither. No entry keeps the legacy colour.
 */
enum class TransferWidgetKind {
    CLEAN_CARD,
    CAPSULE,
    ISLAND
}

/** The legacy (old-pair) widget preferences migration writes. */
data class LegacyWidgetPrefs(
    val show: Boolean,
    val style: TransferWidgetStyle,
    val colorIndex: Int,
    val customColorArgb: Int,
    val hidden: Boolean,
    /** Shared centre anchor "xFraction,yFraction". */
    val anchorPosition: String
)

/**
 * The sixteen family preset colours in their approved order;
 * index is what the saved colour encoding stores. Kept only
 * so a saved preset resolves to its ARGB during migration.
 */
private val FAMILY_PRESET_ARGB: List<Int> = listOf(
    0xFFF97316.toInt(), // Orange
    0xFFF59E0B.toInt(), // Amber
    0xFFEAB308.toInt(), // Yellow
    0xFF84CC16.toInt(), // Lime
    0xFF16A34A.toInt(), // Green
    0xFF0D9488.toInt(), // Teal
    0xFF0891B2.toInt(), // Cyan
    0xFF2563EB.toInt(), // Blue
    0xFF4F46E5.toInt(), // Indigo
    0xFF9333EA.toInt(), // Purple
    0xFFDB2777.toInt(), // Pink
    0xFFDC2626.toInt(), // Red
    0xFF92400E.toInt(), // Brown
    0xFF475569.toInt(), // Slate
    0xFF1C1917.toInt(), // Black
    0xFFFFFFFF.toInt() // White
)

private data class FamilyPlacement(
    val centreX: Float,
    val centreY: Float,
    val hidden: Boolean
)

/** Enabled kinds, or null for the explicit "NONE" all-off. */
private fun decodeFamilyEnabled(
    encoded: String
): Set<TransferWidgetKind>? {
    if (encoded.trim() == "NONE") return null
    return encoded.split(',')
        .mapNotNull { name ->
            TransferWidgetKind.entries
                .firstOrNull { it.name == name.trim() }
        }
        .toSet()
}

/** "KIND=centreX,centreY,hidden;…" — malformed entries dropped. */
private fun decodeFamilyPlacements(
    encoded: String
): Map<TransferWidgetKind, FamilyPlacement> {
    if (encoded.isBlank()) return emptyMap()
    val result = mutableMapOf<TransferWidgetKind, FamilyPlacement>()
    for (entry in encoded.split(';')) {
        val parts = entry.split('=')
        if (parts.size != 2) continue
        val kind = TransferWidgetKind.entries
            .firstOrNull { it.name == parts[0].trim() } ?: continue
        val fields = parts[1].split(',')
        if (fields.size != 3) continue
        val x = fields[0].toFloatOrNull() ?: continue
        val y = fields[1].toFloatOrNull() ?: continue
        // NaN/Infinity parse as floats; coerceIn(NaN) stays
        // NaN and would poison the migrated anchor.
        if (!x.isFinite() || !y.isFinite()) continue
        result[kind] = FamilyPlacement(
            centreX = x.coerceIn(0f, 1f),
            centreY = y.coerceIn(0f, 1f),
            hidden = fields[2].trim() == "1"
        )
    }
    return result
}

/**
 * "KIND=preset,customArgb,fadeArgb,TONE;…" resolved to one
 * ARGB per kind (fade/tone dropped). An entry with no usable
 * colour (custom preset but no custom value) is omitted so
 * the legacy colour survives.
 */
private fun decodeFamilyColours(
    encoded: String
): Map<TransferWidgetKind, Int> {
    if (encoded.isBlank()) return emptyMap()
    val result = mutableMapOf<TransferWidgetKind, Int>()
    for (entry in encoded.split(';')) {
        val parts = entry.split('=')
        if (parts.size != 2) continue
        val kind = TransferWidgetKind.entries
            .firstOrNull { it.name == parts[0].trim() } ?: continue
        val fields = parts[1].split(',')
        if (fields.size != 4) continue
        val preset = fields[0].toIntOrNull() ?: continue
        val custom = fields[1].toIntOrNull() ?: continue
        val argb = when {
            preset in FAMILY_PRESET_ARGB.indices ->
                FAMILY_PRESET_ARGB[preset]
            preset == -1 && custom != 0 -> custom
            else -> continue
        }
        result[kind] = argb
    }
    return result
}

/**
 * Pure family -> legacy migration. Read-time in the settings
 * repository, like the window-material migration; the result
 * is persisted (family strings cleared) on the next write,
 * and re-reading an unmigrated store re-derives the same
 * result, so it is idempotent.
 */
fun migrateWidgetFamilyToLegacy(
    legacy: LegacyWidgetPrefs,
    enabled: String,
    colours: String,
    placements: String
): LegacyWidgetPrefs {
    val decodedEnabled = decodeFamilyEnabled(enabled)
    if (decodedEnabled == null) {
        // Explicit all-off.
        return legacy.copy(show = false, hidden = false)
    }
    val placementMap = decodeFamilyPlacements(placements)
    val colourMap = decodeFamilyColours(colours)
    val legacyKind = when (legacy.style) {
        TransferWidgetStyle.STRIP -> TransferWidgetKind.CLEAN_CARD
        TransferWidgetStyle.BUBBLE -> TransferWidgetKind.CAPSULE
    }
    // Enabled was never written but a colour/placement was
    // (settings could style the legacy kind first): that pick
    // belongs to the legacy kind and must survive.
    val enabledKinds = decodedEnabled.ifEmpty {
        if (colourMap.isEmpty() && placementMap.isEmpty()) {
            return legacy
        }
        setOf(legacyKind)
    }

    fun hiddenOf(kind: TransferWidgetKind): Boolean =
        placementMap[kind]?.hidden
            ?: (kind == legacyKind && legacy.hidden)

    val precedence = listOf(
        TransferWidgetKind.CAPSULE,
        TransferWidgetKind.ISLAND,
        TransferWidgetKind.CLEAN_CARD
    )
    val chosen = precedence.firstOrNull {
        it in enabledKinds && !hiddenOf(it)
    } ?: precedence.first { it in enabledKinds }
    val hidden = enabledKinds.all { hiddenOf(it) }

    val style = when (chosen) {
        TransferWidgetKind.CLEAN_CARD -> TransferWidgetStyle.STRIP
        TransferWidgetKind.CAPSULE,
        TransferWidgetKind.ISLAND -> TransferWidgetStyle.BUBBLE
    }
    val placement = placementMap[chosen]
    val anchor = if (placement == null) {
        legacy.anchorPosition
    } else {
        val (x, y) = when (chosen) {
            TransferWidgetKind.CLEAN_CARD -> placement.centreX to 1f
            TransferWidgetKind.ISLAND -> placement.centreX to 0f
            TransferWidgetKind.CAPSULE ->
                (if (placement.centreX < 0.5f) 0f else 1f) to
                    placement.centreY
        }
        "$x,$y"
    }
    val colourArgb = colourMap[chosen]
    return legacy.copy(
        style = style,
        colorIndex = if (colourArgb != null) -1 else legacy.colorIndex,
        customColorArgb = colourArgb ?: legacy.customColorArgb,
        hidden = hidden,
        anchorPosition = anchor
    )
}

/**
 * Apply the family migration to a whole preference set and
 * clear the family strings. A preference set with no family
 * strings returns unchanged.
 */
fun UserPreferences.withWidgetFamilyMigrated(): UserPreferences {
    if (transferWidgetsEnabled.isBlank() &&
        transferWidgetColours.isBlank() &&
        transferWidgetPlacements.isBlank()
    ) {
        return this
    }
    val migrated = migrateWidgetFamilyToLegacy(
        legacy = LegacyWidgetPrefs(
            show = showTransferWidget,
            style = transferWidgetStyle,
            colorIndex = transferWidgetColor,
            customColorArgb = transferWidgetCustomColorArgb,
            hidden = transferWidgetHidden,
            anchorPosition = transferStripPosition
        ),
        enabled = transferWidgetsEnabled,
        colours = transferWidgetColours,
        placements = transferWidgetPlacements
    )
    return copy(
        showTransferWidget = migrated.show,
        transferWidgetStyle = migrated.style,
        transferWidgetColor = migrated.colorIndex,
        transferWidgetCustomColorArgb = migrated.customColorArgb,
        transferWidgetHidden = migrated.hidden,
        transferStripPosition = migrated.anchorPosition,
        transferWidgetsEnabled = "",
        transferWidgetColours = "",
        transferWidgetPlacements = ""
    )
}
