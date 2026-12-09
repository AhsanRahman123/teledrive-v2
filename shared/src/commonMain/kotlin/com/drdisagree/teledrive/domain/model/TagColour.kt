package com.drdisagree.teledrive.domain.model

/**
 * Colour tags, final decided form (spec §3.6): ONE colour tag per item,
 * picked from this fixed set of colours. Each colour carries a name the
 * user can rename (stored in the catalogue, see TagColourEntity); the
 * [defaultName] is only the name a colour has before it is renamed.
 * There is deliberately no multi-tag, no tag-management page and no
 * `tag:` search syntax — the sidebar colour click does the gathering.
 */
enum class TagColour(val key: String, val defaultName: String, val argb: Long) {
    RED("red", "Red", 0xFFD93025),
    ORANGE("orange", "Orange", 0xFFF29900),
    YELLOW("yellow", "Yellow", 0xFFF9AB00),
    GREEN("green", "Green", 0xFF1E8E3E),
    BLUE("blue", "Blue", 0xFF1A73E8),
    PURPLE("purple", "Purple", 0xFF9334E6),
    GREY("grey", "Grey", 0xFF80868B);

    companion object {
        fun fromKey(key: String?): TagColour? = entries.firstOrNull { it.key == key }
    }
}

/** What kind of catalogue item a tag is attached to. */
enum class TagItemKind {
    FILE,
    FOLDER
}

/** One tagged item: its kind plus its catalogue id. */
data class TagItemRef(val kind: TagItemKind, val itemId: String)
