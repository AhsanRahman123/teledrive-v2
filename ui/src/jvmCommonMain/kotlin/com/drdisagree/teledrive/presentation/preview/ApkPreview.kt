package com.drdisagree.teledrive.presentation.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.preview_apk_min_sdk
import com.drdisagree.teledrive.resources.preview_apk_package
import com.drdisagree.teledrive.resources.preview_apk_target_sdk
import com.drdisagree.teledrive.resources.preview_apk_version
import org.jetbrains.compose.resources.stringResource

/** APK preview: the app's own icon over the facts its manifest declares. */
@Composable
fun ApkPreview(content: PreviewContent.Apk, fallbackName: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (content.iconBytes != null) {
            AsyncImage(
                model = content.iconBytes,
                contentDescription = content.label ?: fallbackName,
                modifier = Modifier.size(128.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Android,
                contentDescription = null,
                modifier = Modifier.size(96.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = content.label ?: fallbackName,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        content.packageName?.let { packageName ->
            Text(
                text = stringResource(Res.string.preview_apk_package, packageName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        val version = listOfNotNull(
            content.versionName,
            content.versionCode?.let { "($it)" }
        ).joinToString(" ")
        if (version.isNotBlank()) {
            Text(
                text = stringResource(Res.string.preview_apk_version, version),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        content.minSdk?.let { minSdk ->
            Text(
                text = stringResource(Res.string.preview_apk_min_sdk, minSdk),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        content.targetSdk?.let { targetSdk ->
            Text(
                text = stringResource(Res.string.preview_apk_target_sdk, targetSdk),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
