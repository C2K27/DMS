package io.github.c2k27.dms.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.c2k27.dms.core.crypto.BiometricStatus
import io.github.c2k27.dms.core.protection.StealthMultiTapDetector
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsLogoMark
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.SpatialEntrance
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.components.spatialGlass
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsGlassDockBg
import io.github.c2k27.dms.ui.theme.DmsLogoViolet
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary

@Composable
internal fun VaultAuthGate(
    state: DmsUiState,
    onConfigurePin: (String) -> Unit,
    onUnlockWithPin: (String) -> Unit,
    onRequestBiometricUnlock: () -> Unit,
    onStealthDuressLogoTriggered: () -> Unit,
    onTryCompleteShakeSecondGate: () -> Boolean,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var pinFieldFocused by remember { mutableStateOf(false) }
    var confirmFieldFocused by remember { mutableStateOf(false) }
    val stealthTapDetector = remember { StealthMultiTapDetector() }
    val stealthInteractionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SpatialEntrance(delayMillis = 0) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .spatialGlass(
                                shape = RoundedCornerShape(22.dp),
                                containerColor = DmsGlassDockBg,
                                rimColor = DmsLogoViolet.copy(alpha = 0.72f),
                                elevation = 16.dp
                            )
                            .clickable(
                                interactionSource = stealthInteractionSource,
                                indication = null
                            ) {
                                if (state.isDuressGestureDryRunActive) return@clickable
                                if (onTryCompleteShakeSecondGate()) {
                                    pinInput = ""
                                    confirmPinInput = ""
                                    localError = null
                                    stealthTapDetector.reset()
                                    return@clickable
                                }
                                if (state.policy.duressLogoTapGestureEnabled &&
                                    stealthTapDetector.recordTap(SystemClock.elapsedRealtime())
                                ) {
                                    pinInput = ""
                                    confirmPinInput = ""
                                    localError = null
                                    onStealthDuressLogoTriggered()
                                }
                            }
                            .testTag("vault_lock_logo_stealth_target"),
                        contentAlignment = Alignment.Center
                    ) {
                        DmsLogoMark(size = 46.dp)
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "AES-256-GCM · OFFLINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextMuted
                    )
                    Text(
                        text = if (state.policy.pinConfigured) "Unlock Vault" else "Create Your PIN",
                        style = MaterialTheme.typography.displaySmall,
                        color = DmsTextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (state.policy.pinConfigured) {
                            if (state.vaultFileCount == 0) {
                                "Encrypted locally on this device."
                            } else {
                                "${state.vaultFileCount} private item(s) encrypted on this device."
                            }
                        } else {
                            "Choose a 4 to 16 digit PIN to lock your private files. Everything stays offline on this device."
                        },
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }

            val lockoutActive = state.pinLockoutRemainingMs > 0L

            if (state.policy.usbConnectWipeEnabled && state.usbWipeGraceRemainingMs > 0L) {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "USB ${state.policy.usbWipeTarget.shortBadge} IN ${DmsFormatters.formatCountdown(state.usbWipeGraceRemainingMs)}",
                    body = "Enter your primary PIN or use biometrics before the countdown reaches zero to cancel this accidental USB wipe.",
                    tone = BadgeTone.CRIMSON,
                    modifier = Modifier.testTag("vault_usb_wipe_countdown_banner")
                )
            }

            if (state.isPreEraseWarningActive && !state.policy.hideSensitivePreviews) {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "AUTO-ERASE IN ${DmsFormatters.formatCountdown(state.inactivityEraseRemainingMs)}",
                    body = "Unlocking with your primary PIN or biometrics automatically checks you in and resets the countdown.",
                    tone = BadgeTone.AMBER,
                    modifier = Modifier.testTag("vault_pre_erase_warning_banner")
                )
            }

            if (state.pendingSharedItems.isNotEmpty()) {
                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "${state.pendingSharedItems.size} SHARED ITEM(S) WAITING",
                    body = "Unlock to save your shared files into the vault.",
                    tone = BadgeTone.EMERALD
                )
            }

            if (lockoutActive) {
                DmsNoticeBanner(
                    icon = Icons.Filled.Warning,
                    title = "TOO MANY ATTEMPTS · WAIT ${DmsFormatters.formatCountdown(state.pinLockoutRemainingMs)}",
                    body = "PIN entry is temporarily paused after repeated wrong tries. Wait for the countdown or use biometrics if enabled.",
                    tone = BadgeTone.AMBER
                )
            }

            SpatialEntrance(delayMillis = 70) {
                DmsCard(
                    activeFocus = pinFieldFocused || confirmFieldFocused || pinInput.isNotEmpty()
                ) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            if (it.length <= 16 && it.all(Char::isDigit)) {
                                pinInput = it
                                localError = null
                            }
                        },
                        enabled = !lockoutActive && !state.isBusy,
                        shape = RoundedCornerShape(12.dp),
                        label = {
                            Text(
                                if (state.policy.pinConfigured) "Enter PIN" else "Choose a PIN (4 to 16 digits)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = dmsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { pinFieldFocused = it.isFocused }
                            .testTag("vault_pin_input")
                    )

                    if (!state.policy.pinConfigured) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = confirmPinInput,
                            onValueChange = {
                                if (it.length <= 16 && it.all(Char::isDigit)) {
                                    confirmPinInput = it
                                    localError = null
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text("Confirm PIN", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = dmsTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { confirmFieldFocused = it.isFocused }
                                .testTag("vault_pin_confirm_input")
                        )
                    }

                    AnimatedVisibility(
                        visible = localError != null,
                        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                        exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
                    ) {
                        localError?.let { err ->
                            Column {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(text = err, color = DmsCrimson, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (state.policy.failedAuthCount > 0 && !lockoutActive) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Wrong PIN attempts: ${state.policy.failedAuthCount}",
                            color = DmsAmber,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    DmsPrimaryButton(
                        text = when {
                            lockoutActive -> "Wait ${DmsFormatters.formatCountdown(state.pinLockoutRemainingMs)}"
                            state.policy.pinConfigured -> "Unlock"
                            else -> "Create PIN & Open"
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (state.policy.pinConfigured) {
                                onUnlockWithPin(pinInput)
                                pinInput = ""
                            } else {
                                when {
                                    pinInput.length < 4 -> localError = "Please enter at least 4 digits."
                                    pinInput != confirmPinInput -> localError = "PINs do not match."
                                    else -> {
                                        onConfigurePin(pinInput)
                                        pinInput = ""
                                        confirmPinInput = ""
                                    }
                                }
                            }
                        },
                        enabled = !lockoutActive && pinInput.length >= 4 && !state.isBusy,
                        testTag = "vault_unlock_submit_button",
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (state.policy.pinConfigured &&
                        state.policy.biometricEnabled &&
                        state.biometricStatus == BiometricStatus.AVAILABLE
                    ) {
                        Spacer(modifier = Modifier.height(10.dp))
                        DmsSecondaryButton(
                            text = "Unlock with Fingerprint / Face",
                            icon = Icons.Filled.Fingerprint,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRequestBiometricUnlock()
                            },
                            testTag = "vault_biometric_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
