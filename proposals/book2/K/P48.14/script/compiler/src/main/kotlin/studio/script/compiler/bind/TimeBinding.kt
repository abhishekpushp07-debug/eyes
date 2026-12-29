package studio.script.compiler.bind

import java.math.BigDecimal
import java.math.RoundingMode
import studio.kernel.AssetId
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import kotlin.math.abs

/** Decimal seconds from resolved options of one choice on one clip. */
internal sealed interface TimeForm {
    val from: String
    val to: String get() = from

    data class At(override val from: String, val within: String) : TimeForm
    data class During(override val from: String, override val to: String, val within: String) : TimeForm
    data class Region(val id: RegionId, override val from: String, override val to: String) : TimeForm
}

internal sealed interface TimeOption {
    data class At(val target: Moment, val within: Int) : TimeOption
    data class During(val target: Stretch, val within: Int) : TimeOption
    data class Region(val clip: AssetId, val id: RegionId, val span: IntRange) : TimeOption
}

internal sealed interface TimeBinding {
    data class Bound(val options: List<TimeOption>) : TimeBinding
    data class Refused(val index: Int, val code: String) : TimeBinding
}

private val seconds = Regex("[0-9]+(?:[.][0-9]+)?")

private fun parse(raw: String): BigDecimal? =
    if (raw.length <= 64 && seconds.matches(raw)) raw.toBigDecimal() else null

/** Both tolerated endpoints must coincide for one ordered stretch to satisfy two declarations. */
private fun TimeOption.touches(other: TimeOption): Boolean = when (this) {
    is TimeOption.At -> other is TimeOption.At && abs(target.frame - other.target.frame) <= within + other.within
    is TimeOption.During -> other is TimeOption.During &&
        abs(target.from - other.target.from) <= within + other.within &&
        abs(target.to - other.target.to) <= within + other.within
    is TimeOption.Region -> other is TimeOption.Region && id == other.id &&
        span.first <= other.span.last && other.span.first <= span.last
}

internal fun bindTimes(
    clip: AssetId,
    frameCount: Int,
    fps: Int,
    forms: List<TimeForm>,
    visible: (RegionId, Int) -> Boolean,
): TimeBinding {
    // The caller supplies validated P48.07 facts. Never clamp authored positions into the clip.
    require(fps in 1..1000 && frameCount in 1..90 * fps)
    val rate = fps.toBigDecimal()
    val length = frameCount.toBigDecimal()
    fun frame(time: BigDecimal): Int? = (time * rate).takeIf { it < length }?.toInt()
    fun tolerance(time: BigDecimal): Int? =
        (time * rate).takeIf { it <= length }?.setScale(0, RoundingMode.CEILING)?.toInt()

    val result = mutableListOf<TimeOption>()
    for ((index, form) in forms.withIndex()) {
        val outside = TimeBinding.Refused(index, "BIND_TIME_OUTSIDE")
        val short = TimeBinding.Refused(index, "BIND_TIME_TOO_SHORT")
        val from = parse(form.from) ?: return outside
        val to = parse(form.to) ?: return outside
        val a = frame(from) ?: return outside
        val b = frame(to) ?: return outside
        if (form !is TimeForm.At && to - from < BigDecimal.ONE) return short
        val option = when (form) {
            is TimeForm.At -> {
                val margin = parse(form.within) ?: return outside
                if (margin < HALF) return short
                if (a == 0 || a == frameCount - 1) return TimeBinding.Refused(index, "BIND_TIME_EDGE")
                TimeOption.At(Moment(clip, a), tolerance(margin) ?: return outside)
            }
            is TimeForm.During -> {
                val margin = parse(form.within) ?: return outside
                if (margin < HALF) return short
                TimeOption.During(Stretch(clip, a, b), tolerance(margin) ?: return outside)
            }
            is TimeForm.Region -> {
                if (form.id.value.isBlank() || (a..b).any { !visible(form.id, it) }) {
                    return TimeBinding.Refused(index, "BIND_TIME_INVISIBLE")
                }
                TimeOption.Region(clip, form.id, a..b)
            }
        }
        if (result.any { it.touches(option) }) return TimeBinding.Refused(index, "BIND_TIME_TOUCH")
        result.add(option)
    }
    return TimeBinding.Bound(result)
}

/** Use for clips with the validated P48.06 strip at frames 0, fps, ... strictly before frameCount. */
internal fun bindStripTimes(
    clip: AssetId,
    frameCount: Int,
    fps: Int,
    forms: List<TimeForm>,
    visible: (RegionId, Int) -> Boolean,
): TimeBinding {
    val bound = bindTimes(clip, frameCount, fps, forms, visible)
    if (bound !is TimeBinding.Bound) return bound
    fun hasStill(start: Int, end: Int): Boolean {
        val first = maxOf(0, start)
        val next = ((first + fps - 1) / fps) * fps
        return next < frameCount && next <= end
    }
    fun near(frame: Int, within: Int) = hasStill(frame - within, frame + within)

    for ((index, option) in bound.options.withIndex()) {
        val shown = when (option) {
            is TimeOption.At -> near(option.target.frame, option.within)
            is TimeOption.During -> near(option.target.from, option.within) && near(option.target.to, option.within)
            is TimeOption.Region -> hasStill(option.span.first, option.span.last)
        }
        if (!shown) return TimeBinding.Refused(index, "BIND_TIME_NO_STILL")
    }
    return bound
}

private val HALF = BigDecimal("0.5")
