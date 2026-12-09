package com.drdisagree.teledrive.presentation.tags

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.TagColour
import com.drdisagree.teledrive.domain.repository.TagRepository
import com.drdisagree.teledrive.presentation.components.TagDot
import androidx.compose.ui.graphics.Color
import org.koin.compose.koinInject

/**
 * The sidebar half of colour tags (spec §3.6): every colour listed by
 * its (renameable) name under the main destinations; clicking one
 * gathers everything wearing it across folders and channels. Renaming
 * a colour lives on the gather screen itself, beside the name.
 */
@Composable
fun TagRailSection(
    selectedColourKey: String?,
    onOpenColour: (TagColour) -> Unit
) {
    val tagRepository = koinInject<TagRepository>()
    val names by tagRepository.observeColourNames()
        .collectAsStateWithLifecycle(TagColour.entries.associateWith { it.defaultName })
    val counts by tagRepository.observeColourCounts()
        .collectAsStateWithLifecycle(emptyMap())

    HorizontalDivider()
    TagColour.entries.forEach { colour ->
        val count = counts[colour] ?: 0
        NavigationRailItem(
            selected = selectedColourKey == colour.key,
            onClick = { onOpenColour(colour) },
            icon = { TagDot(Color(colour.argb)) },
            label = {
                Text(
                    text = if (count > 0) "${names[colour] ?: colour.defaultName} ($count)"
                    else names[colour] ?: colour.defaultName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        )
    }
}
