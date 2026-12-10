package com.drdisagree.teledrive.desktop.viewer

/**
 * The desktop shell's one documented set of cache caps (spec Part 1: hard-capped caches,
 * one set of numbers, enforced in one place each). Before this object existed the caps were
 * scattered or missing: the Coil loader ran on library defaults, and the shared stores'
 * limit was only ever enforced by Android's cleanup worker — nothing on desktop called it.
 *
 * - **Image memory cache** (Coil, holds decoded preview/thumbnail bitmaps): [COIL_MEMORY_CACHE_BYTES].
 * - **Image disk cache** (Coil): [COIL_DISK_CACHE_BYTES].
 * - **Shared on-disk stores** (thumbnails, preview/stream/temp cache entries, managed by
 *   `CacheRepository.enforceLimit`): bounded by the user's own cache-size setting
 *   (`UserPreferences.maxCacheSizeMb`, default 1024 MB). Android enforces it from its
 *   cleanup worker; on desktop it is enforced at startup from `Main`'s deferred
 *   startup action and again the moment the setting changes (SettingsViewModel).
 * - **Preview text**: a single text preview never holds more than the resolver's
 *   256 KB `TEXT_LIMIT` (shared code, unchanged).
 * - **Seek-preview frames**: the video player's persistent seek-thumbnail worker
 *   holds no more than [SEEK_THUMBNAIL_CACHE_BYTES] of exact frames in memory
 *   (spec §6.3, using stremio-native's 16 MiB figure).
 * - The desktop `ThumbnailMemoryCache` stays a no-op by design: Coil's capped memory
 *   cache above is the one bitmap cache, so nothing is double-cached.
 */
object ViewerResourceCaps {

    /** 64 MB of decoded bitmaps in memory — generous for previews, small next to the P1 RAM budget. */
    const val COIL_MEMORY_CACHE_BYTES: Long = 64L * 1024 * 1024

    /** 256 MB of encoded images on disk, inside the app cache dir. */
    const val COIL_DISK_CACHE_BYTES: Long = 256L * 1024 * 1024

    /** 16 MiB of decoded exact seek-preview frames (spec §6.3). */
    const val SEEK_THUMBNAIL_CACHE_BYTES: Long = 16L * 1024 * 1024
}
