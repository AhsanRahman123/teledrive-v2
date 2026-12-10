package com.drdisagree.teledrive.domain.model

/**
 * INHERIT is a UI-only choice. Persisted rows use AUTOMATIC or MANUAL_ONLY.
 * Restored from the modified line (parity item 33): existing indexed files
 * default to MANUAL_ONLY; only an explicit rule prepares previews ahead.
 */
enum class ThumbnailPolicy {
    INHERIT,
    AUTOMATIC,
    MANUAL_ONLY
}
