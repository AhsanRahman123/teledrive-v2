package com.drdisagree.teledrive.domain.model

/**
 * Which engine opens PDFs (spec Part 11.2, Playback settings): the
 * built-in PDFium reader, or the system's default PDF application.
 * The choice is offered on desktop; the built-in reader is the default.
 */
enum class PdfEngine {
    BUILT_IN,
    SYSTEM
}
