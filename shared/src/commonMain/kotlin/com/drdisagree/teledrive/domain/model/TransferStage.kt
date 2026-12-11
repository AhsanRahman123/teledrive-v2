package com.drdisagree.teledrive.domain.model

/** No bytes move during these, so a speed reading would be stale rather than idle. */
enum class TransferStage {
    /** Hashing / staging / resolving the destination before bytes move. */
    PREPARING,
    SEALING,
    JOINING,
    VERIFYING,

    /** Failed attempt, waiting out its backoff before the next try. */
    RETRYING
}
