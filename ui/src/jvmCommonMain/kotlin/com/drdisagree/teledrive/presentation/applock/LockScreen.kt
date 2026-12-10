package com.drdisagree.teledrive.presentation.applock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.security.AppLockPin
import com.drdisagree.teledrive.presentation.platform.LocalDeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.lock_pin_hint
import com.drdisagree.teledrive.resources.lock_pin_not_set
import com.drdisagree.teledrive.resources.lock_pin_wrong
import com.drdisagree.teledrive.resources.lock_prompt_title
import com.drdisagree.teledrive.resources.lock_screen_title
import com.drdisagree.teledrive.resources.lock_unlock
import com.drdisagree.teledrive.resources.settings_app_lock_confirm_pin
import com.drdisagree.teledrive.resources.settings_app_lock_current_pin
import com.drdisagree.teledrive.resources.settings_app_lock_new_pin
import com.drdisagree.teledrive.resources.settings_app_lock_pin_mismatch
import com.drdisagree.teledrive.resources.settings_app_lock_pin_too_short
import org.jetbrains.compose.resources.stringResource

/**
 * App-lock gate. On a PIN platform (desktop) the PIN/password set in
 * Settings is required; elsewhere the device credential prompt runs,
 * falling back to the device credential when biometrics are unavailable.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockScreen(
    pinHash: String = "",
    onUnlockWithPin: (String) -> Boolean = { false },
    onUnlocked: () -> Unit
) {
    val usesPin = LocalPlatformCapabilities.current.appLockUsesPin
    val deviceOwnerGate = LocalDeviceOwnerGate.current
    var statusText by remember { mutableStateOf<String?>(null) }
    var promptTrigger by remember { mutableIntStateOf(0) }
    var pin by remember { mutableStateOf("") }
    val promptTitle = stringResource(Res.string.lock_prompt_title)
    val wrongPinText = stringResource(Res.string.lock_pin_wrong)

    LaunchedEffect(promptTrigger) {
        if (usesPin) return@LaunchedEffect
        deviceOwnerGate.require(
            title = promptTitle,
            subtitle = "",
            onDenied = { error -> statusText = error }
        ) {
            onUnlocked()
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(Res.string.lock_screen_title),
                style = MaterialTheme.typography.titleLarge
            )
            if (usesPin && pinHash.isEmpty()) {
                // App lock was switched on before a PIN existed; there is
                // nothing to verify against, so let the user in to set
                // one instead of locking them out for good.
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.lock_pin_not_set),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            statusText?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(28.dp))
            if (usesPin && pinHash.isNotEmpty()) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it; statusText = null },
                    label = { Text(stringResource(Res.string.lock_pin_hint)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!onUnlockWithPin(pin)) {
                                statusText = wrongPinText
                                pin = ""
                            }
                        }
                    ),
                    modifier = Modifier.widthIn(min = 240.dp, max = 360.dp)
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (!onUnlockWithPin(pin)) {
                            statusText = wrongPinText
                            pin = ""
                        }
                    },
                    enabled = pin.isNotEmpty(),
                    shapes = ButtonDefaults.shapes()
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(Res.string.lock_unlock))
                }
            } else {
                Button(
                    onClick = { if (usesPin) onUnlocked() else promptTrigger++ },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Icon(
                        if (usesPin) Icons.Filled.Lock else Icons.Filled.Fingerprint,
                        contentDescription = null
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(Res.string.lock_unlock))
                }
            }
        }
    }
}

/**
 * Set/change/verify the app-lock PIN. With [currentPinHash] non-empty the
 * current PIN must match first; with [setNewPin] the new PIN is entered
 * twice. [onConfirmed] receives the new PIN (or the verified current one
 * when only verifying, e.g. turning app lock off).
 */
@Composable
fun AppLockPinDialog(
    title: String,
    currentPinHash: String,
    setNewPin: Boolean,
    onConfirmed: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val wrongText = stringResource(Res.string.lock_pin_wrong)
    val tooShortText = stringResource(Res.string.settings_app_lock_pin_too_short)
    val mismatchText = stringResource(Res.string.settings_app_lock_pin_mismatch)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (currentPinHash.isNotEmpty()) {
                    PinField(
                        value = current,
                        onValueChange = { current = it; error = null },
                        label = stringResource(Res.string.settings_app_lock_current_pin)
                    )
                    Spacer(Modifier.height(12.dp))
                }
                if (setNewPin) {
                    PinField(
                        value = newPin,
                        onValueChange = { newPin = it; error = null },
                        label = stringResource(Res.string.settings_app_lock_new_pin)
                    )
                    Spacer(Modifier.height(12.dp))
                    PinField(
                        value = confirm,
                        onValueChange = { confirm = it; error = null },
                        label = stringResource(Res.string.settings_app_lock_confirm_pin)
                    )
                }
                error?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        currentPinHash.isNotEmpty() &&
                            !AppLockPin.verify(current, currentPinHash) ->
                            error = wrongText

                        setNewPin && !AppLockPin.isAcceptable(newPin) ->
                            error = tooShortText

                        setNewPin && newPin != confirm -> error = mismatchText
                        else -> onConfirmed(if (setNewPin) newPin else current)
                    }
                }
            ) { Text(stringResource(Res.string.lock_unlock)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_cancel))
            }
        }
    )
}

@Composable
private fun PinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.widthIn(min = 260.dp, max = 380.dp)
    )
}
