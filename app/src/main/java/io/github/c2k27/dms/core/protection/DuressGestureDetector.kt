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

sealed class ShakeSampleOutcome {
    data object Ignored : ShakeSampleOutcome()
    data object DropSuppressed : ShakeSampleOutcome()
    data object SameDirectionRejected : ShakeSampleOutcome()
    data class PeakRecorded(val count: Int, val required: Int) : ShakeSampleOutcome()
    data object Triggered : ShakeSampleOutcome()
}

/**
 * Hardened pure-Kotlin foreground accelerometer shake detector.
 *
 * Defenses against false triggers from drops, car bumps, and accidental handling:
 * 1. Free-fall / drop detection: total acceleration below [freeFallThresholdMs2] (~0.36g)
 *    engages a [dropSuppressionMillis] lockout and clears any pending peaks so a dropped
 *    phone hitting the floor and bouncing cannot trigger a wipe.
 * 2. Extreme impact ceiling: shocks above [maxShakeG] (~12g) are treated as hard drop
 *    impacts rather than hand shakes and trigger the drop suppression lockout.
 * 3. Bidirectional rhythm requirement: consecutive peaks must reverse direction
 *    (unit-vector dot product <= [maxReversalDot]), rejecting repeated vertical car bumps
 *    or one-way jolts.
 * 4. Tight rhythmic cadence: peaks must be spaced between [minPeakSpacingMillis] and
 *    [maxPeakGapMillis], reaching [requiredPeaks] alternating peaks within [windowMillis].
 */
class DuressShakeDetector(
    private val thresholdG: Double = DEFAULT_THRESHOLD_G,
    private val maxShakeG: Double = DEFAULT_MAX_SHAKE_G,
    private val requiredPeaks: Int = DEFAULT_REQUIRED_PEAKS,
    private val windowMillis: Long = DEFAULT_WINDOW_MILLIS,
    private val minPeakSpacingMillis: Long = DEFAULT_MIN_PEAK_SPACING_MILLIS,
    private val maxPeakGapMillis: Long = DEFAULT_MAX_PEAK_GAP_MILLIS,
    private val maxReversalDot: Double = DEFAULT_MAX_REVERSAL_DOT,
    private val freeFallThresholdMs2: Double = DEFAULT_FREE_FALL_THRESHOLD_MS2,
    private val dropSuppressionMillis: Long = DEFAULT_DROP_SUPPRESSION_MILLIS,
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS
) {
    private val peakTimestamps = ArrayDeque<Long>()
    private var lastAcceptedPeakMillis: Long = Long.MIN_VALUE
    private var lastTriggerMillis: Long = Long.MIN_VALUE
    private var dropSuppressedUntilMillis: Long = Long.MIN_VALUE
    private var hasLastDirection: Boolean = false
    private var lastDirX: Double = 0.0
    private var lastDirY: Double = 0.0
    private var lastDirZ: Double = 0.0

    @Synchronized
    fun recordAcceleration(
        ax: Float,
        ay: Float,
        az: Float,
        timestampMillis: Long
    ): Boolean = recordAccelerationDetailed(ax, ay, az, timestampMillis) == ShakeSampleOutcome.Triggered

    @Synchronized
    fun recordAccelerationDetailed(
        ax: Float,
        ay: Float,
        az: Float,
        timestampMillis: Long
    ): ShakeSampleOutcome {
        if (lastTriggerMillis != Long.MIN_VALUE &&
            timestampMillis - lastTriggerMillis < cooldownMillis
        ) {
            return ShakeSampleOutcome.Ignored
        }

        val dx = ax.toDouble()
        val dy = ay.toDouble()
        val dz = az.toDouble()
        val magnitude = sqrt((dx * dx) + (dy * dy) + (dz * dz))

        // 1. Free-fall detection suppresses the subsequent impact spike and bounce.
        if (magnitude < freeFallThresholdMs2) {
            engageDropSuppression(timestampMillis)
            return ShakeSampleOutcome.DropSuppressed
        }

        if (dropSuppressedUntilMillis != Long.MIN_VALUE) {
            if (timestampMillis < dropSuppressedUntilMillis) {
                return ShakeSampleOutcome.DropSuppressed
            }
            dropSuppressedUntilMillis = Long.MIN_VALUE
        }

        pruneExpired(timestampMillis)

        val netG = abs(magnitude - GRAVITY_STANDARD) / GRAVITY_STANDARD

        // 2. Hard impact ceiling rejects concrete drops even if free-fall sample was missed.
        if (netG > maxShakeG) {
            engageDropSuppression(timestampMillis)
            return ShakeSampleOutcome.DropSuppressed
        }

        if (netG < thresholdG || magnitude < 0.001) {
            return ShakeSampleOutcome.Ignored
        }

        // 3. Reject impact ringing faster than human wrist oscillation.
        if (lastAcceptedPeakMillis != Long.MIN_VALUE &&
            timestampMillis - lastAcceptedPeakMillis < minPeakSpacingMillis
        ) {
            return ShakeSampleOutcome.Ignored
        }

        // 4. Break chain if gap between shakes is too slow (e.g. separate road bumps).
        if (lastAcceptedPeakMillis != Long.MIN_VALUE &&
            timestampMillis - lastAcceptedPeakMillis > maxPeakGapMillis
        ) {
            clearPeakChain()
        }

        val nx = dx / magnitude
        val ny = dy / magnitude
        val nz = dz / magnitude

        // 5. Require alternating direction reversal across peaks (rejects one-way jolts).
        if (hasLastDirection) {
            val dot = (nx * lastDirX) + (ny * lastDirY) + (nz * lastDirZ)
            if (dot > maxReversalDot) {
                return ShakeSampleOutcome.SameDirectionRejected
            }
        }

        peakTimestamps.addLast(timestampMillis)
        lastAcceptedPeakMillis = timestampMillis
        lastDirX = nx
        lastDirY = ny
        lastDirZ = nz
        hasLastDirection = true

        if (peakTimestamps.size >= requiredPeaks) {
            clearPeakChain()
            lastTriggerMillis = timestampMillis
            return ShakeSampleOutcome.Triggered
        }

        return ShakeSampleOutcome.PeakRecorded(
            count = peakTimestamps.size,
            required = requiredPeaks
        )
    }

    @Synchronized
    fun currentPeakCount(nowMillis: Long): Int {
        pruneExpired(nowMillis)
        if (lastAcceptedPeakMillis != Long.MIN_VALUE &&
            nowMillis - lastAcceptedPeakMillis > maxPeakGapMillis
        ) {
            clearPeakChain()
        }
        return peakTimestamps.size
    }

    @Synchronized
    fun isDropSuppressed(nowMillis: Long): Boolean {
        return dropSuppressedUntilMillis != Long.MIN_VALUE && nowMillis < dropSuppressedUntilMillis
    }

    @Synchronized
    fun reset() {
        clearPeakChain()
        lastTriggerMillis = Long.MIN_VALUE
        dropSuppressedUntilMillis = Long.MIN_VALUE
    }

    private fun engageDropSuppression(nowMillis: Long) {
        clearPeakChain()
        dropSuppressedUntilMillis = nowMillis + dropSuppressionMillis
    }

    private fun clearPeakChain() {
        peakTimestamps.clear()
        lastAcceptedPeakMillis = Long.MIN_VALUE
        hasLastDirection = false
        lastDirX = 0.0
        lastDirY = 0.0
        lastDirZ = 0.0
    }

    private fun pruneExpired(nowMillis: Long) {
        while (peakTimestamps.isNotEmpty() && nowMillis - peakTimestamps.first() > windowMillis) {
            peakTimestamps.removeFirst()
        }
        if (peakTimestamps.isEmpty()) {
            lastAcceptedPeakMillis = Long.MIN_VALUE
            hasLastDirection = false
        }
    }

    companion object {
        const val GRAVITY_STANDARD = 9.80665
        const val DEFAULT_THRESHOLD_G = 2.8
        const val DEFAULT_MAX_SHAKE_G = 12.0
        const val DEFAULT_REQUIRED_PEAKS = 4
        const val DEFAULT_WINDOW_MILLIS = 1_500L
        const val DEFAULT_MIN_PEAK_SPACING_MILLIS = 120L
        const val DEFAULT_MAX_PEAK_GAP_MILLIS = 450L
        const val DEFAULT_MAX_REVERSAL_DOT = 0.15
        const val DEFAULT_FREE_FALL_THRESHOLD_MS2 = 3.5
        const val DEFAULT_DROP_SUPPRESSION_MILLIS = 1_600L
        const val DEFAULT_COOLDOWN_MILLIS = 3_000L
    }
}
