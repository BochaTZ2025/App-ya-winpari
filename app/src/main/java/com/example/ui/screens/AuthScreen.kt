package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.AuthSession
import com.example.domain.CountryCode
import com.example.domain.NetworkHelper
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AuthScreen(
    initialMode: String = "login",
    initialPromo: String = "",
    onSignIn: suspend (String, String, CountryCode) -> Result<AuthSession>,
    onSignUp: suspend (String, String, String, String, Boolean, CountryCode) -> Result<AuthSession>,
    onSuccess: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()

    var mode by remember(initialMode) { mutableStateOf(if (initialMode == "register") "register" else "login") }
    var country by remember { mutableStateOf(CountryCode.TZ) }
    var countryMenuOpen by remember { mutableStateOf(false) }

    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var promo by remember(initialPromo) { mutableStateOf(initialPromo) }
    var ageConfirmed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val net = remember(phone, country) {
        if (country == CountryCode.TZ) NetworkHelper.detectNetwork(phone) else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Country picker row
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${country.flag} ${country.displayName}", style = MaterialTheme.typography.bodyMedium)
                    Box {
                        TextButton(onClick = { countryMenuOpen = true }, modifier = Modifier.testTag("auth_country_picker")) {
                            Text("Badili nchi (${country.code})")
                        }
                        DropdownMenu(expanded = countryMenuOpen, onDismissRequest = { countryMenuOpen = false }) {
                            CountryCode.activeCountries.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.flag} ${c.displayName}") },
                                    onClick = {
                                        country = c
                                        countryMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = ext.border)

                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (mode == "register") "Jiunge na WinPari" else "Ingia WinPari",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "kwa namba yako ya simu",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.mutedText
                    )
                }

                // Login / Join now tabs
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("login" to "LOGIN", "register" to "JOIN NOW").forEach { (m, label) ->
                        val active = mode == m
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    mode = m
                                    errorText = null
                                }
                                .testTag("auth_tab_$m"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.primary else ext.mutedText,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            HorizontalDivider(
                                thickness = 2.dp,
                                color = if (active) MaterialTheme.colorScheme.primary else ext.border
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text("Namba ya simu", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = phone,
                    onValueChange = { raw ->
                        phone = if (country == CountryCode.TZ) NetworkHelper.formatLocalPhone(raw)
                        else raw.filter { it.isDigit() || it == ' ' }.take(14)
                    },
                    placeholder = { Text(country.placeholder) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    trailingIcon = {
                        if (net != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondary,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = net.name,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("auth_phone_input")
                )
                if (net != null) {
                    Text(
                        text = "Mtandao umegunduliwa: ${net.name} · ${net.wallet}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }

                Text("Password (tarakimu 4)", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(4) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("auth_pin_input")
                )

                if (mode == "register") {
                    Text("Confirm Password", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { confirmPin = it.filter { ch -> ch.isDigit() }.take(4) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("auth_confirm_pin_input")
                    )

                    Text("Agent Promo Code (optional)", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = promo,
                        onValueChange = { promo = it.uppercase(Locale.ROOT).take(20) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("auth_promo_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { ageConfirmed = !ageConfirmed }
                    ) {
                        Checkbox(
                            checked = ageConfirmed,
                            onCheckedChange = { ageConfirmed = it },
                            modifier = Modifier.testTag("auth_age_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nina miaka 18 au zaidi.", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (errorText != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Text(
                            text = errorText!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(10.dp)
                        )
                    }
                }

                Button(
                    enabled = !busy,
                    onClick = {
                        errorText = null
                        scope.launch {
                            busy = true
                            val res = if (mode == "login") {
                                onSignIn(phone, pin, country)
                            } else {
                                onSignUp(phone, pin, confirmPin, promo, ageConfirmed, country)
                            }
                            busy = false
                            res.onSuccess { onSuccess() }
                                .onFailure { errorText = it.message ?: "Imeshindikana" }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("auth_submit_button")
                ) {
                    Text(
                        text = if (busy) "PLEASE WAIT…" else if (mode == "login") "LOG IN" else "CREATE ACCOUNT",
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (mode == "register") {
                    TextButton(
                        onClick = { mode = "login"; errorText = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ALREADY HAVE AN ACCOUNT? LOGIN", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
