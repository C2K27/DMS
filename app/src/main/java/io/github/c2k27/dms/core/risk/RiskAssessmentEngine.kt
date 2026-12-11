package io.github.c2k27.dms.core.risk

import io.github.c2k27.dms.core.storage.RiskLevel

/**
 * Risk Assessment Engine (core.risk):
 * Evaluates combinations of local signals in a correlation window so isolated benign events
 * (ordinary network drop, battery depletion, wall charging) never cause false-positive lockdowns.
 */
class RiskAssessmentEngine {

    companion object {
        const val CORRELATION_WINDOW_MS = 30L * 60L * 1000L // 30 minutes
    }

    private val recentRealSignals = ArrayDeque<SignalEvent>()

    @Synchronized
    fun ingestAndEvaluate(event: SignalEvent): RiskEvaluation {
        if (!event.isSimulated) {
            pruneWindow(event.timestamp)
            recentRealSignals.addLast(event)
            return evaluateSignals(recentRealSignals.toList(), event)
        }
        return evaluateSignals(listOf(event), event)
    }

    /**
     * Pure deterministic evaluation over an explicit signal sequence (used by both live
     * correlation and isolated Simulation & Testing Mode).
     */
    fun evaluateSignals(
        windowSignals: List<SignalEvent>,
        latestEvent: SignalEvent
    ): RiskEvaluation {
        val types = windowSignals.map { it.type }.toSet()
        val authFailureCount = windowSignals.count { it.type == SignalType.AUTH_FAILURE }

        // Isolated benign signals MUST stay LOW with false-positive suppression
        if (latestEvent.type == SignalType.USB_CHARGING_ONLY && types.size == 1) {
            return RiskEvaluation(
                level = RiskLevel.LOW,
                score = 0,
                rationale = "Ordinary power/wall charging detected. Ignored by design to prevent false alerts.",
                contributingSignals = listOf(latestEvent.type),
                falsePositiveSuppressed = true
            )
        }

        if (latestEvent.type == SignalType.LOW_BATTERY &&
            !types.contains(SignalType.USB_DATA_CONNECTED) &&
            !types.contains(SignalType.ADB_ENABLED_CHANGE)
        ) {
            return RiskEvaluation(
                level = RiskLevel.LOW,
                score = 5,
                rationale = "Battery depletion alone is benign; no coercive signal correlation detected.",
                contributingSignals = listOf(latestEvent.type),
                falsePositiveSuppressed = true
            )
        }

        if ((latestEvent.type == SignalType.NETWORK_DISCONNECTED ||
                latestEvent.type == SignalType.CONNECTIVITY_CHANGED) &&
            types.all { it == SignalType.NETWORK_DISCONNECTED || it == SignalType.CONNECTIVITY_CHANGED }
        ) {
            return RiskEvaluation(
                level = RiskLevel.LOW,
                score = 10,
                rationale = "Isolated connectivity loss suppressed; ordinary signal drop does not trigger lockdown.",
                contributingSignals = listOf(latestEvent.type),
                falsePositiveSuppressed = true
            )
        }

        if (latestEvent.type == SignalType.AIRPLANE_MODE_OFF ||
            latestEvent.type == SignalType.USB_DISCONNECTED
        ) {
            return RiskEvaluation(
                level = RiskLevel.LOW,
                score = 0,
                rationale = "Nominal state restoration recorded.",
                contributingSignals = listOf(latestEvent.type),
                falsePositiveSuppressed = false
            )
        }

        var score = 0
        val reasons = mutableListOf<String>()
        val contributors = mutableListOf<SignalType>()

        fun addWeight(signal: SignalType, points: Int, note: String) {
            if (types.contains(signal)) {
                score += points
                contributors.add(signal)
                reasons.add(note)
            }
        }

        // Individual weighted signals
        addWeight(SignalType.AIRPLANE_MODE_ON, 20, "Airplane mode active")
        addWeight(SignalType.AIRPLANE_THRESHOLD_EXCEEDED, 45, "Airplane mode threshold exceeded")
        addWeight(SignalType.USB_DATA_CONNECTED, 40, "USB data/computer host link detected")
        addWeight(SignalType.ADB_ENABLED_CHANGE, 45, "USB debugging (ADB) enabled")
        addWeight(SignalType.UNEXPECTED_RESTART, 30, "Unexpected reboot/Direct Boot event")
        addWeight(SignalType.SECURITY_CONFIG_CHANGE, 35, "Device security configuration altered")
        addWeight(SignalType.PROTECTED_ACCESS_ATTEMPT, 35, "Unauthorized vault access probe")
        addWeight(SignalType.INACTIVITY_LOCK_EXPIRED, 40, "Inactivity lock timer expired")
        addWeight(SignalType.INACTIVITY_ERASE_EXPIRED, 85, "Inactivity vault erasure timer expired")
        addWeight(SignalType.BACKGROUND_RESTRICTED, 25, "OS background execution restricted")
        addWeight(SignalType.BADUSB_COMPOSITE_SPOOF, 80, "Composite USB audio + HID keyboard spoof detected")
        addWeight(SignalType.BADUSB_UNTRUSTED_HID, 55, "Untrusted external hardware keyboard attached")
        addWeight(SignalType.BADUSB_INJECTION_BURST, 90, "Automated hardware keystroke injection burst blocked")

        if (authFailureCount > 0) {
            val failWeight = (authFailureCount * 22).coerceAtMost(75)
            score += failWeight
            contributors.add(SignalType.AUTH_FAILURE)
            reasons.add("$authFailureCount consecutive authentication failure(s)")
        }

        // High-risk correlation bonuses (classic forensic extraction / Faraday / seizure patterns)
        if (types.contains(SignalType.AIRPLANE_MODE_ON) && types.contains(SignalType.USB_DATA_CONNECTED)) {
            score += 30
            reasons.add("CORRELATION: Network isolation + USB computer link")
        }
        if (types.contains(SignalType.USB_DATA_CONNECTED) && types.contains(SignalType.ADB_ENABLED_CHANGE)) {
            score += 30
            reasons.add("CORRELATION: Active USB host + ADB debugging")
        }
        if (types.contains(SignalType.UNEXPECTED_RESTART) && types.contains(SignalType.PROTECTED_ACCESS_ATTEMPT)) {
            score += 25
            reasons.add("CORRELATION: Reboot followed by vault probe")
        }
        if (types.contains(SignalType.NETWORK_DISCONNECTED) && types.contains(SignalType.USB_DATA_CONNECTED)) {
            score += 20
            reasons.add("CORRELATION: Connectivity drop + USB computer host")
        }
        if (types.contains(SignalType.BADUSB_UNTRUSTED_HID) &&
            (types.contains(SignalType.AIRPLANE_MODE_ON) || types.contains(SignalType.USB_DATA_CONNECTED))
        ) {
            score += 25
            reasons.add("CORRELATION: Untrusted HID keyboard with active USB/isolation")
        }

        val clampedScore = score.coerceIn(0, 100)
        val level = when {
            clampedScore >= 70 -> RiskLevel.HIGH
            clampedScore >= 35 -> RiskLevel.ELEVATED
            else -> RiskLevel.LOW
        }

        val rationale = if (reasons.isEmpty()) {
            "Low-risk local event logged without protective escalation."
        } else {
            reasons.joinToString(" · ")
        }

        return RiskEvaluation(
            level = level,
            score = clampedScore,
            rationale = rationale,
            contributingSignals = contributors.distinct(),
            falsePositiveSuppressed = level == RiskLevel.LOW && clampedScore > 0
        )
    }

    @Synchronized
    fun clearWindow() {
        recentRealSignals.clear()
    }

    private fun pruneWindow(nowMillis: Long) {
        while (recentRealSignals.isNotEmpty() &&
            (nowMillis - recentRealSignals.first().timestamp) > CORRELATION_WINDOW_MS
        ) {
            recentRealSignals.removeFirst()
        }
    }
}
