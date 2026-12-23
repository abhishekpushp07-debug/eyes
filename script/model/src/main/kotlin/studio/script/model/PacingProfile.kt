package studio.script.model

import kotlinx.serialization.Serializable
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ValidationScope
import studio.kernel.validate

/**
 * Starting values for a roughly fifteen-minute opening episode, pending playtest tuning.
 * Default typing spans 12–24 characters per second, clamped to 350–3600 ms per bubble.
 * A second bubble from the same sender follows after 300 ms. Story gaps are compressed
 * to 450–4200 ms, adding 650 ms per natural-log unit of elapsed story minutes.
 * Explicit silence lasts 6 s. Read receipts wait 200–650 ms. The final lock screen holds
 * for 2 s. FAST keeps 45% of delays and 55% of typing time to preserve readability.
 */
@Serializable
// Keep the serialized fields flat so writers can edit this table directly.
@Suppress("LongParameterList")
public data class PacingProfile(
    val minCps: Double = MIN_CPS,
    val maxCps: Double = MAX_CPS,
    val minTypingMs: Long = MIN_TYPING_MS,
    val maxTypingMs: Long = MAX_TYPING_MS,
    val bubbleGapMs: Long = BUBBLE_GAP_MS,
    val floorMs: Long = FLOOR_MS,
    val ceilMs: Long = CEIL_MS,
    val scale: Double = SCALE,
    val silenceMs: Long = SILENCE_MS,
    val minReadMs: Long = MIN_READ_MS,
    val maxReadMs: Long = MAX_READ_MS,
    val lockHoldMs: Long = LOCK_HOLD_MS,
    val fastMultiplier: Double = FAST_MULTIPLIER,
    val fastTypingMultiplier: Double = FAST_TYPING_MULTIPLIER,
) {
    public fun validate(): Outcome<PacingProfile> =
        validate {
            checkPacing(this@PacingProfile)
            this@PacingProfile
        }
}

internal fun ValidationScope.checkPacing(profile: PacingProfile) {
    with(profile) {
        range("minCps", minCps > ZERO && minCps <= maxCps && maxCps.isFinite(), "positive, ordered typing speeds")
        range("minTypingMs", minTypingMs >= NO_DELAY && minTypingMs < maxTypingMs, "minimum below maximum typing time")
        range("bubbleGapMs", bubbleGapMs >= NO_DELAY, "nonnegative bubble gap")
        range("floorMs", floorMs >= NO_DELAY && floorMs < ceilMs, "nonnegative floor below ceiling")
        range("scale", scale.isFinite() && scale >= ZERO, "finite nonnegative gap scale")
        range("silenceMs", silenceMs >= NO_DELAY, "nonnegative silence")
        range("minReadMs", minReadMs >= NO_DELAY && minReadMs <= maxReadMs, "ordered nonnegative read delays")
        range("lockHoldMs", lockHoldMs >= NO_DELAY, "nonnegative lock-screen hold")
        range("fastMultiplier", fastMultiplier in MIN_FAST..NORMAL, "multiplier from 0.2 to 1")
        range("fastTypingMultiplier", fastTypingMultiplier in MIN_FAST..NORMAL, "multiplier from 0.2 to 1")
    }
}

private fun ValidationScope.range(
    field: String,
    valid: Boolean,
    expectation: String,
) {
    check(valid, ProblemCode.SEMANTIC_PACING_RANGE, fieldRef("pacing.$field")) {
        "Invalid pacing.$field, expected $expectation"
    }
}

private const val MIN_FAST = 0.2
private const val NORMAL = 1.0
private const val ZERO = 0.0
private const val NO_DELAY = 0L
private const val MIN_CPS = 12.0
private const val MAX_CPS = 24.0
private const val MIN_TYPING_MS = 350L
private const val MAX_TYPING_MS = 3600L
private const val BUBBLE_GAP_MS = 300L
private const val FLOOR_MS = 450L
private const val CEIL_MS = 4200L
private const val SCALE = 650.0
private const val SILENCE_MS = 6000L
private const val MIN_READ_MS = 200L
private const val MAX_READ_MS = 650L
private const val LOCK_HOLD_MS = 2000L
private const val FAST_MULTIPLIER = 0.45
private const val FAST_TYPING_MULTIPLIER = 0.55
