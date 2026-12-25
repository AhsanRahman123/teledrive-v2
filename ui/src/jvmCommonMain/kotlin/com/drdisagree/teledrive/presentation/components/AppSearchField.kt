package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The one search/text field for the PC app (2.1.10): archive,
 * files, search, queue search, playlist, settings, dialogs,
 * rename, find bars all render through here so placeholder
 * and entered text can never clip vertically again.
 *
 * Root cause of the archive clip: a forced height(44.dp) on
 * an OutlinedTextField whose own content padding + line
 * height need 56dp (the same B3 lesson ToolSearchField
 * already carried). This component therefore never forces
 * a height below [SEARCH_FIELD_MIN_HEIGHT_DP], and its text
 * style carries a 24sp line height so Bengali conjuncts and
 * other tall glyphs fit whole inside the field.
 */
const val SEARCH_FIELD_MIN_HEIGHT_DP = 56
const val SEARCH_FIELD_LINE_HEIGHT_SP = 24

/** True when a forced field height would clip its text. */
fun searchFieldHeightClips(heightDp: Int): Boolean =
    heightDp < SEARCH_FIELD_MIN_HEIGHT_DP

@Composable
fun AppSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    label: String? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    // Player queue search sits on the themed player panel,
    // not the app surface: callers there pass panel colours
    // (guardian F3) so text never matches its background.
    colors: TextFieldColors? = null
) {
    val textStyle = MaterialTheme.typography.bodyMedium.copy(
        lineHeight = SEARCH_FIELD_LINE_HEIGHT_SP.sp
    )
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        colors = colors ?: appSearchFieldColors(),
        placeholder = {
            Text(
                placeholder,
                style = textStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        label = label?.let {
            {
                Text(
                    it,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant,
                    maxLines = 1
                )
            }
        },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = true,
        enabled = enabled,
        isError = isError,
        supportingText = supportingText,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textStyle = textStyle,
        modifier = modifier.heightIn(min = SEARCH_FIELD_MIN_HEIGHT_DP.dp)
    )
}

/** TextFieldValue twin (rename keeps its selection state). */
@Composable
fun AppSearchField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val textStyle = MaterialTheme.typography.bodyMedium.copy(
        lineHeight = SEARCH_FIELD_LINE_HEIGHT_SP.sp
    )
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        colors = appSearchFieldColors(),
        placeholder = {
            Text(
                placeholder,
                style = textStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        label = label?.let {
            {
                Text(
                    it,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant,
                    maxLines = 1
                )
            }
        },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textStyle = textStyle,
        modifier = modifier.heightIn(min = SEARCH_FIELD_MIN_HEIGHT_DP.dp)
    )
}

/**
 * Explicit field colours (2.1.24 point 8): text, hint, label
 * and cursor always come from the colour scheme that owns the
 * surface under the field — never inherited from a player
 * panel's content colour, which put dark Title/Artist search
 * text on a dark dialog (invisible). Callers on a themed
 * panel still pass their own [TextFieldColors].
 */
@Composable
fun appSearchFieldColors(): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        disabledTextColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        disabledContainerColor = MaterialTheme.colorScheme.surface,
        cursorColor = MaterialTheme.colorScheme.primary,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        focusedLeadingIconColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        focusedTrailingIconColor = MaterialTheme.colorScheme
            .onSurfaceVariant,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme
            .onSurfaceVariant
    )
