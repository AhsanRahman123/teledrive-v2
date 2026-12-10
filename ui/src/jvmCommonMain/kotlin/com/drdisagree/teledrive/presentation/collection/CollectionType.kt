package com.drdisagree.teledrive.presentation.collection

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.collection_archived_empty
import com.drdisagree.teledrive.resources.collection_archived_subtitle
import com.drdisagree.teledrive.resources.collection_archived_title
import com.drdisagree.teledrive.resources.collection_favorites_empty
import com.drdisagree.teledrive.resources.collection_favorites_subtitle
import com.drdisagree.teledrive.resources.collection_favorites_title
import com.drdisagree.teledrive.resources.collection_hidden_empty
import com.drdisagree.teledrive.resources.collection_hidden_subtitle
import com.drdisagree.teledrive.resources.collection_hidden_title
import com.drdisagree.teledrive.resources.collection_offline_empty
import com.drdisagree.teledrive.resources.collection_offline_subtitle
import com.drdisagree.teledrive.resources.collection_offline_title
import com.drdisagree.teledrive.resources.collection_archives_title
import com.drdisagree.teledrive.resources.collection_audio_title
import com.drdisagree.teledrive.resources.collection_category_empty
import com.drdisagree.teledrive.resources.collection_category_subtitle
import com.drdisagree.teledrive.resources.collection_documents_title
import com.drdisagree.teledrive.resources.collection_images_title
import com.drdisagree.teledrive.resources.collection_other_title
import com.drdisagree.teledrive.resources.collection_videos_title
import org.jetbrains.compose.resources.StringResource

enum class CollectionType(
    val titleRes: StringResource,
    val subtitleRes: StringResource,
    val icon: ImageVector,
    val emptyMessageRes: StringResource,
    /** Non-null for the Home category tiles: the file type this collection gathers. */
    val category: FileCategory? = null
) {
    FAVORITES(
        titleRes = Res.string.collection_favorites_title,
        subtitleRes = Res.string.collection_favorites_subtitle,
        icon = Icons.Filled.Star,
        emptyMessageRes = Res.string.collection_favorites_empty
    ),
    AVAILABLE_OFFLINE(
        titleRes = Res.string.collection_offline_title,
        subtitleRes = Res.string.collection_offline_subtitle,
        icon = Icons.Filled.OfflinePin,
        emptyMessageRes = Res.string.collection_offline_empty
    ),
    ARCHIVED(
        titleRes = Res.string.collection_archived_title,
        subtitleRes = Res.string.collection_archived_subtitle,
        icon = Icons.Filled.Archive,
        emptyMessageRes = Res.string.collection_archived_empty
    ),
    HIDDEN(
        titleRes = Res.string.collection_hidden_title,
        subtitleRes = Res.string.collection_hidden_subtitle,
        icon = Icons.Filled.VisibilityOff,
        emptyMessageRes = Res.string.collection_hidden_empty
    ),

    // The phone Home category set (FileCategory.entries, as in the
    // storage legend): one tile per type, each opening this same
    // collection screen filtered to that type across every folder.
    IMAGES(
        titleRes = Res.string.collection_images_title,
        subtitleRes = Res.string.collection_category_subtitle,
        icon = Icons.Filled.Photo,
        emptyMessageRes = Res.string.collection_category_empty,
        category = FileCategory.IMAGE
    ),
    VIDEOS(
        titleRes = Res.string.collection_videos_title,
        subtitleRes = Res.string.collection_category_subtitle,
        icon = Icons.Filled.Movie,
        emptyMessageRes = Res.string.collection_category_empty,
        category = FileCategory.VIDEO
    ),
    AUDIO(
        titleRes = Res.string.collection_audio_title,
        subtitleRes = Res.string.collection_category_subtitle,
        icon = Icons.Filled.MusicNote,
        emptyMessageRes = Res.string.collection_category_empty,
        category = FileCategory.AUDIO
    ),
    DOCUMENTS(
        titleRes = Res.string.collection_documents_title,
        subtitleRes = Res.string.collection_category_subtitle,
        icon = Icons.Filled.Description,
        emptyMessageRes = Res.string.collection_category_empty,
        category = FileCategory.DOCUMENT
    ),
    ARCHIVES(
        titleRes = Res.string.collection_archives_title,
        subtitleRes = Res.string.collection_category_subtitle,
        icon = Icons.Filled.Archive,
        emptyMessageRes = Res.string.collection_category_empty,
        category = FileCategory.ARCHIVE
    ),
    OTHER(
        titleRes = Res.string.collection_other_title,
        subtitleRes = Res.string.collection_category_subtitle,
        icon = Icons.Filled.InsertDriveFile,
        emptyMessageRes = Res.string.collection_category_empty,
        category = FileCategory.OTHER
    );

    companion object {
        /** The category tiles, in phone Home order. */
        val categoryTypes: List<CollectionType> = entries.filter { it.category != null }

        fun forCategory(category: FileCategory): CollectionType =
            categoryTypes.first { it.category == category }
    }
}
