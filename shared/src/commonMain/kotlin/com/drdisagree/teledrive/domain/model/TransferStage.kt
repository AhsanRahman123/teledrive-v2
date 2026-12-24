package com.drdisagree.teledrive.domain.model

/** No bytes move during these, so a speed reading would be stale rather than idle. */
enum class TransferStage {
    /**
     * Legacy unnamed bucket (hashing / staging / resolving). Kept so
     * rows written by older builds still read; new work names its
     * stage below instead — one word covering dedupe, limits,
     * thumbnail, pacer and send hid a minute-long stall (D33).
     */
    PREPARING,

    /** Limits round-trip and the cheap up-front hash, before bytes move. */
    CHECKING,

    /** Making the upload thumbnail / APK icon. Bounded, never the minute. */
    THUMBNAIL,

    /**
     * Handed to Telegram, waiting for the first byte to move: pacer /
     * flood wait and TDLib's own start live here, named, instead of
     * sitting under "Preparing · 0 B".
     */
    WAITING_TELEGRAM,

    /** Nearly-full disk: bounded wait for space before scratch/seal growth. */
    WAITING_DISK,
    SEALING,
    JOINING,
    VERIFYING,

    /** Failed attempt, waiting out its backoff before the next try. */
    RETRYING,

    /**
     * Telegram confirmed the post; the local mapping/commit is
     * landing. Persisted with the message id on the transfer row
     * as the first write after confirmation, so a kill here is
     * reconciled against Telegram on recovery instead of blindly
     * resending and double-posting (Q5).
     */
    COMMITTING
}
