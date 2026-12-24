package io.github.c2k27.dms.core.protection

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-Kotlin stealth multi-tap detector for the Vault lock-screen emblem.
 * Counts rapid taps within [windowMillis] and fires once [requiredTaps] is reached,
 * then enforces [cooldownMillis] to prevent accidental duplicate triggers.
 */
class StealthMultiTapDetector(
    private val requiredTaps: Int = DEFAULT_REQUIRED_TAPS,
    private val windowMillis: Long = DEFAULT_WINDOW_MILLIS,
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS
) {
    private val tapTimestamps = ArrayDeque<Long>()
    private var lastTriggerMillis: Long = Long.MIN_VALUE

    @Synchronized
    fun recordTap(timestampMillis: Long): Boolean {
        if (lastTriggerMillis != Long.MIN_VALUE &&
            timestampMillis - lastTriggerMillis < cooldownMillis
        ) {
            return false
        }

        pruneExpired(timestampMillis)
        tapTimestamps.addLast(timestampMillis)

        if (tapTimestamps.size >= requiredTaps) {
            tapTimestamps.clear()
            lastTriggerMillis = timestampMillis
            return true
        }
        return false
    }

    @Synchronized
    fun currentTapCount(nowMillis: Long): Int {
        pruneExpired(nowMillis)
        return tapTimestamps.size
    }

    @Synchronized
    fun reset() {
        tapTimestamps.clear()
        lastTriggerMillis = Long.MIN_VALUE
    }

    private fun pruneExpired(nowMillis: Long) {
        while (tapTimestamps.isNotEmpty() && nowMillis - tapTimestamps.first() > windowMillis) {
            tapTimestamps.removeFirst()
        }
    }

    companion object {
        const val DEFAULT_REQUIRED_TAPS = 7
        const val DEFAULT_WINDOW_MILLIS = 2_500L
        const val DEFAULT_COOLDOWN_MILLIS = 3_000L
    }
}

/**
 * Pure-Kotlin orientation-independent foreground accelerometer shake detector.
 * Uses net acceleration above Earth gravity (|sqrt(x^2 + y^2 + z^2) - g| / g) so
 * normal holding, walking, or orientation changes never trigger false wipes.
 */
class DuressShakeDetector(
    private val thresholdG: Double = DEFAULT_THRESHOLD_G,
    private val requiredPeaks: Int = DEFAULT_REQUIRED_PEAKS,
    private val windowMillis: Long = DEFAULT_WINDOW_MILLIS,
    private val minPeakSpacingMillis: Long = DEFAULT_MIN_PEAK_SPACING_MILLIS,
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS
) {
    private val peakTimestamps = ArrayDeque<Long>()
    private var lastAcceptedPeakMillis: Long = Long.MIN_VALUE
    private var lastTriggerMillis: Long = Long.MIN_VALUE

    @Synchronized
    fun recordAcceleration(
        ax: Float,
        ay: Float,
        az: Float,
        timestampMillis: Long
    ): Boolean {
        if (lastTriggerMillis != Long.MIN_VALUE &&
            timestampMillis - lastTriggerMillis < cooldownMillis
        ) {
            return false
        }

        pruneExpired(timestampMillis)

        val magnitude = sqrt(
            (ax.toDouble() * ax.toDouble()) +
                (ay.toDouble() * ay.toDouble()) +
                (az.toDouble() * az.toDouble())
        )
        val netG = abs(magnitude - GRAVITY_STANDARD) / GRAVITY_STANDARD
        if (netG < thresholdG) {
            return false
        }

        if (lastAcceptedPeakMillis != Long.MIN_VALUE &&
            timestampMillis - lastAcceptedPeakMillis < minPeakSpacingMillis
        ) {
            return false
        }

        peakTimestamps.addLast(timestampMillis)
        lastAcceptedPeakMillis = timestampMillis

        if (peakTimestamps.size >= requiredPeaks) {
            peakTimestamps.clear()
            lastAcceptedPeakMillis = Long.MIN_VALUE
            lastTriggerMillis = timestampMillis
            return true
        }
        return false
    }

    @Synchronized
    fun currentPeakCount(nowMillis: Long): Int {
        pruneExpired(nowMillis)
        return peakTimestamps.size
    }

    @Synchronized
    fun reset() {
        peakTimestamps.clear()
        lastAcceptedPeakMillis = Long.MIN_VALUE
        lastTriggerMillis = Long.MIN_VALUE
    }

    private fun pruneExpired(nowMillis: Long) {
        while (peakTimestamps.isNotEmpty() && nowMillis - peakTimestamps.first() > windowMillis) {
            peakTimestamps.removeFirst()
        }
    }

    companion object {
        const val GRAVITY_STANDARD = 9.80665
        const val DEFAULT_THRESHOLD_G = 2.7
        const val DEFAULT_REQUIRED_PEAKS = 3
        const val DEFAULT_WINDOW_MILLIS = 1_200L
        const val DEFAULT_MIN_PEAK_SPACING_MILLIS = 150L
        const val DEFAULT_COOLDOWN_MILLIS = 3_000L
    }
}
