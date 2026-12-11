package com.drdisagree.teledrive.desktop.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.media.ApkInfo
import com.drdisagree.teledrive.core.media.ApkInspector
import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.desktop.archive.ArchiveFormat
import com.drdisagree.teledrive.desktop.archive.RemoteArchiveReader
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.preview.ApkPreview
import com.drdisagree.teledrive.presentation.preview.PreviewContent
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * APK preview for an APK that only lives on Telegram: an APK is a
 * zip, so its listing comes from the central directory and only
 * AndroidManifest.xml, resources.arsc and the icon entries are
 * fetched — a 314 MB APK shows its icon and facts after a few
 * hundred KB, never a whole download and never a blank page. While
 * those ranges arrive the stage and true fetched count are shown;
 * a failure is a named state with the file's name and size.
 */
@Composable
fun ApkRemotePreview(
    file: DriveFile,
    sourceFactory: () -> MediaByteSource,
    modifier: Modifier = Modifier
) {
    var content by remember(file.id) { mutableStateOf<PreviewContent.Apk?>(null) }
    var failure by remember(file.id) { mutableStateOf<String?>(null) }
    var fetched by remember(file.id) { mutableLongStateOf(0L) }

    LaunchedEffect(file.id) {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                RemoteArchiveReader.open(
                    source = sourceFactory(),
                    format = ArchiveFormat.ZIP,
                    onBytesFetched = { fetched = it }
                ).use { reader ->
                    val names = reader.entries.map { it.path }.toSet()
                    val info = ApkInspector.inspectEntries { name ->
                        if (name in names) {
                            runCatching { reader.extractBytes(name) }.getOrNull()
                        } else {
                            null
                        }
                    }
                    PreviewContent.Apk(
                        iconBytes = info?.let { apkIconBytes(reader, it, names) },
                        label = info?.label,
                        packageName = info?.packageName,
                        versionName = info?.versionName,
                        versionCode = info?.versionCode,
                        minSdk = info?.minSdk,
                        targetSdk = info?.targetSdk,
                        permissions = info?.permissions.orEmpty(),
                        sizeBytes = file.sizeBytes
                    )
                }
            }
        }
        result.fold(
            onSuccess = { content = it },
            onFailure = {
                failure = it.message ?: "This APK could not be read online"
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        val ready = content
        when {
            ready != null -> ApkPreview(content = ready, fallbackName = file.name)
            failure != null -> Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(
                    10.dp, Alignment.CenterVertically
                ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = Formatters.bytes(file.sizeBytes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "The APK preview could not be read online: $failure. " +
                        "Download it to install or inspect it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            else -> Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Reading ${file.name} online",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Text(
                    text = "Only the manifest and icon are fetched, " +
                        "not the whole ${Formatters.bytes(file.sizeBytes)} APK.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = "${Formatters.bytes(fetched)} fetched so far",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
    }
}

/** Icon bytes from the ranged reader: adaptive layers composited, else raster. */
private fun apkIconBytes(
    reader: RemoteArchiveReader,
    info: ApkInfo,
    names: Set<String>
): ByteArray? {
    fun entry(path: String?): ByteArray? =
        path?.takeIf { it in names }?.let {
            runCatching { reader.extractBytes(it) }.getOrNull()
        }

    if (info.hasAdaptiveIcon) {
        val foreground = entry(info.adaptiveForegroundPath)
            ?.let { ImageIO.read(it.inputStream()) }
        if (foreground != null) {
            val background = entry(info.adaptiveBackgroundPath)
                ?.let { ImageIO.read(it.inputStream()) }
            val size = maxOf(foreground.width, foreground.height, 192)
            val canvas = java.awt.image.BufferedImage(
                size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB
            )
            canvas.createGraphics().apply {
                if (background != null) {
                    drawImage(background, 0, 0, size, size, null)
                } else {
                    // ?.let: a public API property from another
                    // module cannot smart-cast after a null check.
                    info.adaptiveBackgroundColor?.let { backgroundColor ->
                        color = java.awt.Color(backgroundColor, true)
                        fillRect(0, 0, size, size)
                    }
                }
                drawImage(foreground, 0, 0, size, size, null)
                dispose()
            }
            val out = ByteArrayOutputStream()
            ImageIO.write(canvas, "png", out)
            return out.toByteArray()
        }
    }
    entry(info.iconEntryPath)?.let { return it }
    // Fallback: the best-named launcher raster in the listing.
    val candidate = names
        .filter { name ->
            val lower = name.lowercase()
            (lower.endsWith(".png") || lower.endsWith(".webp") ||
                lower.endsWith(".jpg") || lower.endsWith(".jpeg")) &&
                (lower.contains("ic_launcher") || lower.contains("app_icon") ||
                    lower.contains("icon"))
        }
        .maxByOrNull { name ->
            val lower = name.lowercase()
            when {
                lower.contains("xxxhdpi") -> 640
                lower.contains("xxhdpi") -> 480
                lower.contains("xhdpi") -> 320
                lower.contains("hdpi") -> 240
                else -> 0
            }
        }
    return entry(candidate)
}
