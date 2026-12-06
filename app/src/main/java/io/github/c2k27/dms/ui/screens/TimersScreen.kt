package io.github.c2k27.dms.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.storage.DmsPolicyConfig
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPresetChipGrid
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.JetBrainsMonoFontFamily

// All 15 required presets (+ Custom button in DmsPresetChipGrid)
private val INACTIVITY_PRESETS: List<Pair<String, Long>> = listOf(
    "5m" to 5L,
    "15m" to 15L,
    "30m" to 30L,
    "1h" to 60L,
    "6h" to 360L,
    "12h" to 720L,
    "24h" to 1_440L,
    "1w" to 10_080L,
    "2w" to 20_160L,
    "1m" to 43_200L,
    "3m" to 129_600L,
    "6m" to 259_200L,
    "12m" to 525_600L,
    "2y" to 1_051_200L,
    "3y" to 1_576_800L
)

@Composable
fun TimersScreen(
    state: DmsUiState,
    onUpdatePolicy: ((DmsPolicyConfig) -> DmsPolicyConfig) -> Unit,
    onResetInactivityClock: () -> Unit,
    modifier: Modifier = Modifier
) {
    var customTarget by remember { mutableStateOf<String?>(null) } // "lock" or "erase"
    var customMinutesText by remember { mutableStateOf("60") }
    var showEnableEraseWarningDialog by remember { mutableStateOf(false) }

    val isCustomLock = INACTIVITY_PRESETS.none { it.second == state.policy.inactivityLockMinutes }
    val isCustomErase = INACTIVITY_PRESETS.none { it.second == state.policy.inactivityEraseMinutes }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Anchor Timestamps Card
        item(key = "timer_anchor_card") {
            DmsCard {
                Text(
                    text = "DEAD MAN'S SWITCH ANCHOR",
                    style = MaterialTheme.typography.labelMedium,
                    color = DmsTextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                DmsKeyValueRow(
                    label = "Last Successful Auth",
                    value = DmsFormatters.formatTimestamp(state.policy.lastAuthTimestamp)
                )
                DmsKeyValueRow(
                    label = "Last Explicit Activity",
                    value = DmsFormatters.formatTimestamp(state.policy.lastActivityTimestamp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onResetInactivityClock,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DmsEmerald.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("timers_refresh_anchor_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, tint = DmsEmerald, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CHECK IN · REFRESH COUNTDOWN ANCHOR", color = DmsEmerald, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            }
        }

        // Level 1: Inactivity Vault Lock & Session Invalidation
        item(key = "timer_lock_card") {
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.LockClock,
                            contentDescription = "Inactivity lock timer",
                            tint = DmsEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VAULT LOCK & SESSION INVALIDATION",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.inactivityLockEnabled) "LEVEL 1" else "OFF",
                        tone = if (state.policy.inactivityLockEnabled) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                    )
                }

                DmsToggleRow(
                    title = "Enable Inactivity Auto-Lock",
                    subtitle = "Locks vault, zeroes RAM session keys, scrubs cache, and requires fresh auth",
                    checked = state.policy.inactivityLockEnabled,
                    onCheckedChange = { enabled -> onUpdatePolicy { it.copy(inactivityLockEnabled = enabled) } },
                    testTag = "timer_lock_toggle"
                )

                DmsKeyValueRow(
                    label = "Remaining Before Lock",
                    value = when {
                        !state.policy.inactivityLockEnabled -> "DISABLED"
                        state.policy.isVaultLocked -> "ALREADY LOCKED"
                        else -> DmsFormatters.formatCountdown(state.inactivityLockRemainingMs)
                    },
                    valueColor = if (state.policy.inactivityLockEnabled) DmsEmerald else DmsTextMuted
                )

                DmsDivider()
                Text(
                    text = "INACTIVITY LOCK THRESHOLD",
                    style = MaterialTheme.typography.labelSmall,
                    color = DmsTextMuted
                )
                Spacer(modifier = Modifier.height(6.dp))

                DmsPresetChipGrid(
                    options = INACTIVITY_PRESETS,
                    selectedValue = state.policy.inactivityLockMinutes,
                    onSelect = { mins -> onUpdatePolicy { it.copy(inactivityLockMinutes = mins) } },
                    onCustomClick = {
                        customMinutesText = state.policy.inactivityLockMinutes.toString()
                        customTarget = "lock"
                    },
                    isCustomSelected = isCustomLock,
                    tagPrefix = "timer_lock"
                )
            }
        }

        // Level 2A: Inactivity Cryptographic Vault Erasure
        item(key = "timer_erase_card") {
            DmsCard(
                borderColor = if (state.policy.inactivityEraseEnabled) DmsCrimson.copy(alpha = 0.7f) else DmsBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.DeleteForever,
                            contentDescription = "Cryptographic vault erasure timer",
                            tint = DmsCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CRYPTOGRAPHIC VAULT ERASURE",
                            style = MaterialTheme.typography.labelMedium,
                            color = DmsCrimson
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.inactivityEraseEnabled) "ARMED" else "OFF",
                        tone = if (state.policy.inactivityEraseEnabled) BadgeTone.CRIMSON else BadgeTone.NEUTRAL
                    )
                }

                DmsToggleRow(
                    title = "Enable Expiration Key Destruction",
                    subtitle = "Destroys AndroidKeyStore vault master key if no successful DMS auth occurs before expiration",
                    checked = state.policy.inactivityEraseEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            showEnableEraseWarningDialog = true
                        } else {
                            onUpdatePolicy { it.copy(inactivityEraseEnabled = false) }
                        }
                    },
                    accentColor = DmsCrimson,
                    testTag = "timer_erase_toggle"
                )

                DmsKeyValueRow(
                    label = "Remaining Before Key Destruction",
                    value = if (state.policy.inactivityEraseEnabled) {
                        DmsFormatters.formatCountdown(state.inactivityEraseRemainingMs)
                    } else {
                        "DISABLED"
                    },
                    valueColor = if (state.policy.inactivityEraseEnabled) DmsCrimson else DmsTextMuted
                )

                DmsDivider()
                Text(
                    text = "EXPIRATION THRESHOLD (ANCHORED TO LAST AUTH)",
                    style = MaterialTheme.typography.labelSmall,
                    color = DmsTextMuted
                )
                Spacer(modifier = Modifier.height(6.dp))

                DmsPresetChipGrid(
                    options = INACTIVITY_PRESETS,
                    selectedValue = state.policy.inactivityEraseMinutes,
                    onSelect = { mins -> onUpdatePolicy { it.copy(inactivityEraseMinutes = mins) } },
                    onCustomClick = {
                        customMinutesText = state.policy.inactivityEraseMinutes.toString()
                        customTarget = "erase"
                    },
                    isCustomSelected = isCustomErase,
                    tagPrefix = "timer_erase"
                )

                Spacer(modifier = Modifier.height(10.dp))
                DmsNoticeBanner(
                    icon = Icons.Outlined.Info,
                    title = "STRICT SCOPE BOUNDARY",
                    body = "Inactivity expiration only destroys DMS vault keys and local encrypted blobs. Full-device factory reset is never automated by timers and remains isolated under Settings -> Device Owner controls.",
                    tone = BadgeTone.NEUTRAL
                )
            }
        }
    }

    // Confirm Enabling Inactivity Key Erasure
    if (showEnableEraseWarningDialog) {
        AlertDialog(
            onDismissRequest = { showEnableEraseWarningDialog = false },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text(
                    text = "ARM EXPIRATION KEY DESTRUCTION?",
                    color = DmsCrimson,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.policy.isBackupRecent) {
                        DmsNoticeBanner(
                            icon = Icons.Filled.Warning,
                            title = "NO RECENT VERIFIED BACKUP",
                            body = "Export a .dmsvault backup to external storage or USB OTG before arming automatic key destruction.",
                            tone = BadgeTone.CRIMSON
                        )
                    }
                    Text(
                        text = "If you do not authenticate with DMS for ${DmsFormatters.formatDurationMinutes(state.policy.inactivityEraseMinutes)}, the vault master key will be permanently destroyed offline.",
                        color = DmsTextPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdatePolicy { it.copy(inactivityEraseEnabled = true) }
                        showEnableEraseWarningDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DmsCrimson, contentColor = DmsTextPrimary),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("confirm_arm_erase_timer")
                ) {
                    Text("ARM TIMER", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnableEraseWarningDialog = false }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }

    // Custom Minutes Dialog
    customTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { customTarget = null },
            containerColor = DmsSurface,
            shape = RoundedCornerShape(8.dp),
            title = {
                Text(
                    text = if (target == "lock") "CUSTOM LOCK DURATION" else "CUSTOM ERASURE DURATION",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 8) customMinutesText = it },
                    label = { Text("Duration in minutes (min 5)", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DmsEmerald,
                        unfocusedBorderColor = DmsBorder,
                        focusedTextColor = DmsTextPrimary,
                        unfocusedTextColor = DmsTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_custom_minutes_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mins = customMinutesText.toLongOrNull()?.coerceAtLeast(5L) ?: 60L
                        if (target == "lock") {
                            onUpdatePolicy { it.copy(inactivityLockMinutes = mins) }
                        } else {
                            onUpdatePolicy { it.copy(inactivityEraseMinutes = mins) }
                        }
                        customTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DmsEmerald, contentColor = DmsPureBlack),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("SAVE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { customTarget = null }) {
                    Text("CANCEL", color = DmsTextSecondary, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        )
    }
}
