package com.example.ui.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.domain.Lang
import com.example.domain.SecuritySettings

object SecurityLockHelper {
    fun canUseBiometric(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val status = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.BIOMETRIC_STRONG
        )
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeLabel: String,
        onSuccess: () -> Unit,
        onFallbackPin: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onFallbackPin()
                } else {
                    onError(errString.toString())
                }
            }
        }
        val prompt = BiometricPrompt(activity, executor, callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeLabel)
            .build()
        prompt.authenticate(info)
    }
}

@Composable
fun SecurityGateDialog(
    visible: Boolean,
    lang: Lang,
    securitySettings: SecuritySettings,
    activity: FragmentActivity?,
    title: String,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    val context = LocalContext.current
    val biometricReady = remember(context, securitySettings.biometricEnabled) {
        securitySettings.biometricEnabled && activity != null && SecurityLockHelper.canUseBiometric(context)
    }
    var pinInput by remember(visible) { mutableStateOf("") }
    var errorMsg by remember(visible) { mutableStateOf<String?>(null) }

    LaunchedEffect(visible, biometricReady) {
        if (visible && biometricReady && activity != null) {
            SecurityLockHelper.launchBiometricPrompt(
                activity = activity,
                title = title,
                subtitle = if (lang == Lang.SW) "Thibitisha kwa alama ya kidole au uso" else "Confirm using fingerprint or face",
                negativeLabel = if (lang == Lang.SW) "Tumia PIN" else "Use PIN",
                onSuccess = onUnlocked,
                onFallbackPin = { /* reveal PIN fallback */ },
                onError = { err -> errorMsg = err }
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (lang == Lang.SW) "Weka PIN yako ya usalama (tarakimu 4) kuendelea."
                    else "Enter your 4-digit security PIN to continue.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("PIN (4 digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("security_gate_pin_input")
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (biometricReady && activity != null) {
                    OutlinedButton(
                        onClick = {
                            SecurityLockHelper.launchBiometricPrompt(
                                activity = activity,
                                title = title,
                                subtitle = if (lang == Lang.SW) "Thibitisha utambulisho wako" else "Verify your identity",
                                negativeLabel = if (lang == Lang.SW) "PIN" else "PIN",
                                onSuccess = onUnlocked,
                                onFallbackPin = {},
                                onError = { errorMsg = it }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("security_gate_biometric_btn")
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null)
                            Text(if (lang == Lang.SW) "Tumia Alama ya Kidole" else "Use Biometric")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (securitySettings.securityPin.isBlank() || pinInput == securitySettings.securityPin) {
                        onUnlocked()
                    } else {
                        errorMsg = if (lang == Lang.SW) "PIN si sahihi" else "Incorrect PIN"
                    }
                },
                enabled = pinInput.length == 4,
                modifier = Modifier.testTag("security_gate_confirm_btn")
            ) {
                Text(if (lang == Lang.SW) "Thibitisha" else "Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("security_gate_cancel_btn")) {
                Text(if (lang == Lang.SW) "Funga" else "Cancel")
            }
        }
    )
}
