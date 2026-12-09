package com.drdisagree.teledrive.desktop.ui.image

import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.model.DriveFile

/**
 * The folder-scope rule for images (spec Part 5, §0.6): the image viewer's
 * whole world is the sequence it was opened from — the folder/channel's own
 * file list, exactly as the preview sequence resolved it. Prev/next, the
 * filmstrip and the slideshow walk this list and nothing else; a neighbouring
 * folder's images can never leak in, because they are never in the list.
 */
object FolderImageScope {

    /** The images of [sequence], in the sequence's own order. */
    fun imagesIn(sequence: List<DriveFile>): List<DriveFile> =
        sequence.filter { MimeTypes.isImage(it.mimeType) }

    /** Position of [fileId] inside [images], or -1 when it is not an image of the scope. */
    fun indexOf(images: List<DriveFile>, fileId: String): Int =
        images.indexOfFirst { it.id == fileId }
}
