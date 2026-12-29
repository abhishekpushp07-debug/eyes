package studio.engine.vm

import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ControlTarget
import studio.script.model.ir.Details
import studio.script.model.ir.Grounds
import studio.script.model.ir.Moment
import studio.script.model.ir.Phrase
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/** The forms that hold other things. A selection of another form arrives in its arm as null. */
internal fun Target.holdingMatch(submitted: Target): Boolean =
    when (this) {
        is Phrase -> accepts(submitted as? Phrase)
        is Details -> accepts(submitted as? Details)
        is SetOf -> accepts(submitted as? SetOf)
        is Grounds -> accepts(submitted)
        is ControlTarget -> accepts(submitted as? ControlTarget)
        is ClauseTarget -> submitted is ClauseTarget && allows(submitted.picked)
        else -> timedMatch(submitted)
    }

/** How near is near enough belongs to the declaration alone. What a submission says about it is not read. */
private fun Target.timedMatch(submitted: Target): Boolean =
    when (this) {
        is Moment -> accepts(submitted as? Moment)
        is Stretch -> accepts(submitted as? Stretch)
        is RegionAt -> accepts(submitted as? RegionAt)
        is SpanTarget -> accepts(submitted as? SpanTarget)
        else -> this == submitted
    }

/** No word more is allowed. */
private fun Phrase.accepts(selected: Phrase?): Boolean =
    selected != null && of.matches(selected.of) && words.asItStands() == selected.words.asItStands()

/**
 * What the player marks stands on his screen, so only capitals and spaces are levelled. A vowel sign or a currency sign
 * makes another word of it. The fold that drops such signs is for typed search.
 */
internal fun String.asItStands(): String =
    Normalizer
        .normalize(this, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
        .trim()
        .replace(spaces, " ")

private fun Details.accepts(selected: Details?): Boolean = selected != null && of.matches(selected.of)

/** Each selected thing needs a declared one of its own. Two loose declarations may both fit the same thing. */
private fun SetOf.accepts(selected: SetOf?): Boolean {
    if (selected == null || selected.items.size !in enough..items.size) return false
    val declared = items.toList()
    val fitting = selected.items.map { thing -> declared.indices.filter { declared[it].matches(thing) } }
    return pairUp(fitting).size == fitting.size
}

private fun ControlTarget.accepts(selected: ControlTarget?): Boolean {
    if (selected == null || control != selected.control) return false
    val declared = on ?: return selected.on == null
    return selected.on?.let(declared::matches) == true
}

private fun Moment.accepts(selected: Moment?): Boolean =
    selected != null && clip == selected.clip && near(frame, selected.frame, within)

private fun Stretch.accepts(selected: Stretch?): Boolean =
    selected != null && clip == selected.clip && near(from, selected.from, within) && near(to, selected.to, within)

private fun near(
    declared: Int,
    selected: Int,
    within: Int,
): Boolean = abs(declared - selected) <= within

private fun RegionAt.accepts(selected: RegionAt?): Boolean =
    selected != null && clip == selected.clip && region == selected.region && selected.frame in frame..through

/** Like a time of day: at least half of what was marked lies inside. */
private fun SpanTarget.accepts(selected: SpanTarget?): Boolean {
    if (selected == null || lane != selected.lane) return false
    val inside = minOf(to, selected.to) - maxOf(from, selected.from)
    val outside = selected.to - selected.from - inside
    return inside >= maxOf(outside, NOTHING)
}

private val spaces = Regex("\\s+")
private const val NOTHING = 0L
