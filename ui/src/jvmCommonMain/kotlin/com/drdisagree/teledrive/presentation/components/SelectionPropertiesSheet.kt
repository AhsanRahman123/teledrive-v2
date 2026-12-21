package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.drdisagree.teledrive.domain.model.SelectionBreakdown
import com.drdisagree.teledrive.domain.model.SelectionProperties
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_close
import com.drdisagree.teledrive.resources.properties_by_content
import com.drdisagree.teledrive.resources.properties_by_type
import com.drdisagree.teledrive.resources.properties_counting
import com.drdisagree.teledrive.resources.properties_exact_bytes
import com.drdisagree.teledrive.resources.properties_files
import com.drdisagree.teledrive.resources.properties_folders
import com.drdisagree.teledrive.resources.properties_largest
import com.drdisagree.teledrive.resources.properties_title
import com.drdisagree.teledrive.resources.properties_total_size
import java.text.NumberFormat
import org.jetbrains.compose.resources.stringResource

/**
 * Universal Properties for a selection: deep counts, exact bytes,
 * content/file-type breakdowns and the 20 largest files, counted
 * from the index. A null [properties] means counting is running.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionPropertiesSheet(
    properties: SelectionProperties?,
    onDismiss: () -> Unit
) {
    if (LocalAndroidLayout.current) {
        ModalBottomSheet(onDismissRequest = onDismiss) {
            SelectionPropertiesContent(properties, onDismiss)
        }
    } else {
        Dialog(onDismissRequest = onDismiss) {
            Surface(
                shape = MaterialTheme.shapes.large,
                tonalElevation = 6.dp
            ) {
                SelectionPropertiesContent(properties, onDismiss)
            }
        }
    }
}

@Composable
private fun SelectionPropertiesContent(
    properties: SelectionProperties?,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 320.dp, max = 560.dp)
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            text = stringResource(Res.string.properties_title),
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(16.dp))
        if (properties == null) {
            Text(stringResource(Res.string.properties_counting))
        } else {
            PropertyRow(
                stringResource(Res.string.properties_files),
                properties.fileCount.toString()
            )
            PropertyRow(
                stringResource(Res.string.properties_folders),
                properties.folderCount.toString()
            )
            PropertyRow(
                stringResource(Res.string.properties_total_size),
                Formatters.bytes(properties.totalBytes)
            )
            PropertyRow(
                stringResource(Res.string.properties_exact_bytes),
                NumberFormat.getIntegerInstance().format(properties.totalBytes)
            )
            BreakdownSection(
                stringResource(Res.string.properties_by_content),
                properties.byCategory
            )
            BreakdownSection(
                stringResource(Res.string.properties_by_type),
                properties.byType
            )
            if (properties.largest.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Text(
                    stringResource(Res.string.properties_largest),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                properties.largest.forEach { file ->
                    PropertyRow(file.name, Formatters.bytes(file.sizeBytes))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onDismiss) {
            Text(stringResource(Res.string.common_close))
        }
    }
}

@Composable
private fun BreakdownSection(title: String, rows: List<SelectionBreakdown>) {
    if (rows.isEmpty()) return
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    Text(title, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    rows.forEach { row ->
        PropertyRow(
            "${row.label} (${row.fileCount})",
            Formatters.bytes(row.totalBytes)
        )
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(text = value)
    }
}
