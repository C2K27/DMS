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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.core.risk.SignalEvent
import io.github.c2k27.dms.core.risk.SignalType
import io.github.c2k27.dms.core.storage.RiskLevel
import io.github.c2k27.dms.ui.DmsUiState
import io.github.c2k27.dms.ui.components.BadgeTone
import io.github.c2k27.dms.ui.components.DmsCard
import io.github.c2k27.dms.ui.components.DmsNoticeBanner
import io.github.c2k27.dms.ui.components.SectionHeader
import io.github.c2k27.dms.ui.components.StatusBadge
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.JetBrainsMonoFontFamily

private data class SimScenarioSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val signals: () -> List<SignalEvent>
)

private val SIMULATION_SCENARIOS = listOf(
    SimScenarioSpec(
        id = "net_drop",
        title = "Wi-Fi / Mobile Data Loss (Isolated)",
        subtitle = "Verifies false-positive suppression on ordinary connectivity drop",
        signals = { listOf(SignalEvent(SignalType.NETWORK_DISCONNECTED, detail = "SIM_NET_DROP", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "airplane_expiry",
        title = "Airplane Mode Threshold Expiry",
        subtitle = "Evaluates configured Level 1 responses (never triggers device wipe)",
        signals = {
            listOf(
                SignalEvent(SignalType.AIRPLANE_MODE_ON, detail = "SIM_AIRPLANE_ON", isSimulated = true),
                SignalEvent(SignalType.AIRPLANE_THRESHOLD_EXCEEDED, detail = "SIM_AIRPLANE_EXP", isSimulated = true)
            )
        }
    ),
    SimScenarioSpec(
        id = "usb_charge",
        title = "USB Wall / AC Charging Only",
        subtitle = "Verifies ordinary charging produces zero alerts or lockdowns",
        signals = { listOf(SignalEvent(SignalType.USB_CHARGING_ONLY, detail = "SIM_AC_CHARGE", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "usb_data",
        title = "USB Computer / Data Host Connection",
        subtitle = "Tests elevated risk & Level 1 vault lockdown upon data host link",
        signals = { listOf(SignalEvent(SignalType.USB_DATA_CONNECTED, detail = "SIM_USB_HOST", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "airplane_plus_usb",
        title = "Correlated: Airplane Mode + USB Host",
        subtitle = "Simulates forensic extraction pattern -> HIGH risk escalation",
        signals = {
            listOf(
                SignalEvent(SignalType.AIRPLANE_MODE_ON, detail = "SIM_AIRPLANE_ON", isSimulated = true),
                SignalEvent(SignalType.USB_DATA_CONNECTED, detail = "SIM_USB_HOST", isSimulated = true)
            )
        }
    ),
    SimScenarioSpec(
        id = "adb_change",
        title = "USB Debugging (ADB) Enabled",
        subtitle = "Tests ADB state change alert and Level 1 containment",
        signals = { listOf(SignalEvent(SignalType.ADB_ENABLED_CHANGE, detail = "SIM_ADB_ON", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "badusb_audio_spoof",
        title = "BadUSB: Spoofed USB-C Headphone (Audio + HID)",
        subtitle = "Simulates a USB accessory claiming Audio while exposing a hidden HID keyboard",
        signals = { listOf(SignalEvent(SignalType.BADUSB_COMPOSITE_SPOOF, detail = "SIM_USB:DEAD:BEEF AUDIO+HID_KEYBOARD", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "badusb_burst",
        title = "Rubber Ducky Hardware Keystroke Burst",
        subtitle = "Simulates superhuman external HID keystroke injection (>=10 keys in <250ms)",
        signals = { listOf(SignalEvent(SignalType.BADUSB_INJECTION_BURST, detail = "SIM_HID_BURST", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "device_restart",
        title = "Unexpected Device Restart / Direct Boot",
        subtitle = "Verifies vault stays locked and requires fresh auth after reboot",
        signals = { listOf(SignalEvent(SignalType.UNEXPECTED_RESTART, detail = "SIM_BOOT", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "low_battery",
        title = "Low Battery Depletion (Benign)",
        subtitle = "Verifies battery drain alone never triggers false-positive protection",
        signals = { listOf(SignalEvent(SignalType.LOW_BATTERY, detail = "SIM_BATT_LOW", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "bg_restricted",
        title = "OS Background Execution Restricted",
        subtitle = "Simulates OEM Doze/standby restriction warning alert",
        signals = { listOf(SignalEvent(SignalType.BACKGROUND_RESTRICTED, detail = "SIM_BG_RESTRICT", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "auth_failures",
        title = "Repeated Authentication Failures (3x)",
        subtitle = "Simulates brute-force PIN/biometric probes triggering escalation",
        signals = {
            listOf(
                SignalEvent(SignalType.AUTH_FAILURE, detail = "SIM_AUTH_1", isSimulated = true),
                SignalEvent(SignalType.AUTH_FAILURE, detail = "SIM_AUTH_2", isSimulated = true),
                SignalEvent(SignalType.AUTH_FAILURE, detail = "SIM_AUTH_3", isSimulated = true)
            )
        }
    ),
    SimScenarioSpec(
        id = "key_destruction_dryrun",
        title = "Key Destruction Policy Dry-Run",
        subtitle = "Evaluates INACTIVITY_ERASE_EXPIRED decision safely (no real keys touched)",
        signals = { listOf(SignalEvent(SignalType.INACTIVITY_ERASE_EXPIRED, detail = "SIM_ERASE_DRYRUN", isSimulated = true)) }
    ),
    SimScenarioSpec(
        id = "backup_restore_probe",
        title = "Reboot + Vault Access Probe Correlation",
        subtitle = "Simulates post-boot vault access attempt & backup recovery readiness check",
        signals = {
            listOf(
                SignalEvent(SignalType.UNEXPECTED_RESTART, detail = "SIM_BOOT", isSimulated = true),
                SignalEvent(SignalType.PROTECTED_ACCESS_ATTEMPT, detail = "SIM_PROBE", isSimulated = true)
            )
        }
    )
)

@Composable
fun SimulationScreen(
    state: DmsUiState,
    onRunScenario: (String, List<SignalEvent>) -> Unit,
    onClearSimulationHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "sim_banner") {
            DmsNoticeBanner(
                icon = Icons.Outlined.Science,
                title = "ISOLATED DRY-RUN DIAGNOSTIC SANDBOX",
                body = "All scenarios execute the real Risk Assessment and Policy Engines against your active rules in strict dry-run mode. Real vault keys, encrypted files, and live locks are NEVER modified.",
                tone = BadgeTone.EMERALD
            )
        }

        item(key = "sim_scenarios_header") {
            SectionHeader(title = "Signal & Threat Scenarios", trailing = "${SIMULATION_SCENARIOS.size} TESTS")
        }

        items(SIMULATION_SCENARIOS, key = { it.id }) { spec ->
            DmsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = spec.title,
                            color = DmsTextPrimary,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = spec.subtitle,
                            color = DmsTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { onRunScenario(spec.title, spec.signals()) },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("sim_run_${spec.id}")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Run simulation", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("RUN", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    }
                }
            }
        }

        item(key = "sim_results_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Dry-Run Evaluation Output",
                    modifier = Modifier.weight(1f)
                )
                if (state.simulationResults.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearSimulationHistory,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DmsBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("sim_clear_history")
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear simulated results", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("CLEAR", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }
                }
            }
        }

        if (state.simulationResults.isEmpty()) {
            item(key = "sim_results_empty") {
                DmsCard {
                    Text(
                        text = "Run any scenario above to inspect calculated risk score (0–100), false-positive suppression, and dispatched Policy Engine actions.",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            items(state.simulationResults.indices.toList(), key = { idx -> "sim_res_$idx" }) { idx ->
                val res = state.simulationResults[idx]
                val tone = when (res.riskEvaluation.level) {
                    RiskLevel.LOW -> BadgeTone.EMERALD
                    RiskLevel.ELEVATED -> BadgeTone.AMBER
                    RiskLevel.HIGH -> BadgeTone.CRIMSON
                }
                DmsCard(
                    borderColor = when (res.riskEvaluation.level) {
                        RiskLevel.HIGH -> DmsCrimson.copy(alpha = 0.6f)
                        RiskLevel.ELEVATED -> DmsAmber.copy(alpha = 0.5f)
                        RiskLevel.LOW -> DmsBorder
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = res.scenarioName,
                            color = DmsTextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            text = "${res.riskEvaluation.level.code} · ${res.riskEvaluation.score}/100",
                            tone = tone
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "RATIONALE: ${res.riskEvaluation.rationale}",
                        color = DmsTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "POLICY: ${res.policyDecision.summary}",
                        color = if (res.riskEvaluation.falsePositiveSuppressed) DmsEmerald else DmsTextPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "REAL VAULT MODIFIED: NO (ISOLATED DRY-RUN)",
                        color = DmsTextMuted,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}
