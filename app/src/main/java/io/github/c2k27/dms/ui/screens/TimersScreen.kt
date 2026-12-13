package io.github.c2k27.dms.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import io.github.c2k27.dms.ui.components.DmsDestructiveButton
import io.github.c2k27.dms.ui.components.DmsDivider
import io.github.c2k27.dms.ui.components.DmsFormatters
import io.github.c2k27.dms.ui.components.DmsKeyValueRow
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.DmsPresetChipGrid
import io.github.c2k27.dms.ui.components.DmsPrimaryButton
import io.github.c2k27.dms.ui.components.DmsSecondaryButton
import io.github.c2k27.dms.ui.components.DmsToggleRow
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.components.dmsTextFieldColors
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily
import io.github.c2k27.dms.ui.theme.SpaceGroteskFontFamily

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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Dead Man's Switch Anchor Header & Panel
        item(key = "timer_anchor_card") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = "DEAD MAN'S SWITCH ANCHOR",
                        style = MaterialTheme.typography.labelMedium,
                        color = DmsTextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Inactivity Timers",
                        style = MaterialTheme.typography.headlineMedium,
                        color = DmsTextPrimary
                    )
                }

                DmsCard {
                    DmsKeyValueRow(
                        label = "Last successful auth",
                        value = DmsFormatters.formatTimestamp(state.policy.lastAuthTimestamp)
                    )
                    DmsDivider()
                    DmsKeyValueRow(
                        label = "Last explicit activity",
                        value = DmsFormatters.formatTimestamp(state.policy.lastActivityTimestamp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    DmsSecondaryButton(
                        text = "Check In & Refresh Anchor",
                        icon = Icons.Outlined.Refresh,
                        accentTextColor = DmsEmerald,
                        borderColor = DmsEmerald.copy(alpha = 0.45f),
                        onClick = onResetInactivityClock,
                        testTag = "timers_refresh_anchor_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Level 1: Inactivity Vault Lock & Session Invalidation
        item(key = "timer_lock_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            text = "Vault Auto-Lock",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsTextPrimary
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.inactivityLockEnabled) "LEVEL 1" else "OFF",
                        tone = if (state.policy.inactivityLockEnabled) BadgeTone.EMERALD else BadgeTone.NEUTRAL
                    )
                }

                DmsCard {
                    DmsToggleRow(
                        title = "Enable Inactivity Auto-Lock",
                        subtitle = "Locks vault, zeroes RAM session keys, scrubs cache, and requires fresh auth",
                        checked = state.policy.inactivityLockEnabled,
                        onCheckedChange = { enabled -> onUpdatePolicy { it.copy(inactivityLockEnabled = enabled) } },
                        testTag = "timer_lock_toggle"
                    )

                    DmsDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Remaining before lock",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DmsTextSecondary
                        )
                        Text(
                            text = when {
                                !state.policy.inactivityLockEnabled -> "Disabled"
                                state.policy.isVaultLocked -> "Locked"
                                else -> DmsFormatters.formatCountdown(state.inactivityLockRemainingMs)
                            },
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (state.policy.inactivityLockEnabled) DmsEmerald else DmsTextMuted
                        )
                    }

                    DmsDivider()
                    Text(
                        text = "INACTIVITY LOCK THRESHOLD",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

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
        }

        // 3. Level 2A: Inactivity Cryptographic Vault Erasure
        item(key = "timer_erase_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            text = "Cryptographic Vault Erasure",
                            style = MaterialTheme.typography.titleMedium,
                            color = DmsCrimson
                        )
                    }
                    StatusBadge(
                        text = if (state.policy.inactivityEraseEnabled) "ARMED" else "OFF",
                        tone = if (state.policy.inactivityEraseEnabled) BadgeTone.CRIMSON else BadgeTone.NEUTRAL
                    )
                }

                DmsCard(
                    borderColor = if (state.policy.inactivityEraseEnabled) DmsCrimson.copy(alpha = 0.45f) else DmsHairline
                ) {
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

                    DmsDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Remaining before erasure",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DmsTextSecondary
                        )
                        Text(
                            text = if (state.policy.inactivityEraseEnabled) {
                                DmsFormatters.formatCountdown(state.inactivityEraseRemainingMs)
                            } else {
                                "Disabled"
                            },
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (state.policy.inactivityEraseEnabled) DmsCrimson else DmsTextMuted
                        )
                    }

                    DmsDivider()
                    Text(
                        text = "EXPIRATION THRESHOLD (ANCHORED TO LAST AUTH)",
                        style = MaterialTheme.typography.labelSmall,
                        color = DmsTextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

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

                    Spacer(modifier = Modifier.height(14.dp))
                    DmsNoticeBanner(
                        icon = Icons.Outlined.Info,
                        title = "STRICT SCOPE BOUNDARY",
                        body = "Inactivity expiration only destroys DMS vault keys and local encrypted blobs. Full-device factory reset is never automated by timers and remains isolated under Settings -> Device Owner controls.",
                        tone = BadgeTone.NEUTRAL
                    )
                }
            }
        }
    }

    // Confirm Enabling Inactivity Key Erasure
    if (showEnableEraseWarningDialog) {
        AlertDialog(
            onDismissRequest = { showEnableEraseWarningDialog = false },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Arm Expiration Key Destruction?",
                    color = DmsCrimson,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                DmsDestructiveButton(
                    text = "Arm Timer",
                    filled = true,
                    onClick = {
                        onUpdatePolicy { it.copy(inactivityEraseEnabled = true) }
                        showEnableEraseWarningDialog = false
                    },
                    testTag = "confirm_arm_erase_timer"
                )
            },
            dismissButton = {
                TextButton(onClick = { showEnableEraseWarningDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = DmsTextSecondary,
                        fontFamily = IbmPlexSansFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }

    // Custom Minutes Dialog
    customTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { customTarget = null },
            containerColor = DmsSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = if (target == "lock") "Custom Lock Duration" else "Custom Erasure Duration",
                    style = MaterialTheme.typography.titleLarge,
                    color = DmsTextPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 8) customMinutesText = it },
                    label = { Text("Duration in minutes (min 5)", fontFamily = IbmPlexSansFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = dmsTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_custom_minutes_input")
                )
            },
            confirmButton = {
                DmsPrimaryButton(
                    text = "Save",
                    onClick = {
                        val mins = customMinutesText.toLongOrNull()?.coerceAtLeast(5L) ?: 60L
                        if (target == "lock") {
                            onUpdatePolicy { it.copy(inactivityLockMinutes = mins) }
                        } else {
                            onUpdatePolicy { it.copy(inactivityEraseMinutes = mins) }
                        }
                        customTarget = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { customTarget = null }) {
                    Text(
                        text = "Cancel",
                        color = DmsTextSecondary,
                        fontFamily = IbmPlexSansFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }
}
