package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.SeasonTree

/**
 * From which evening of the [season] on somebody can hold this file, or null when another season opens it. Whoever could read
 * its name or its picture sooner would know what is to come. On several phones nobody holds it before the phone on which it
 * lies, and nobody at all when he takes that phone up only in a later season: a pin and a line open it for their own.
 */
internal fun FileEntry.opensIn(
    season: SeasonTree,
    phones: PhoneCast?,
): Int? {
    val held = if (phones == null) FIRST_LINE else phones.heldFrom(season.season.id, details.folder) ?: return null
    val shown =
        when (gate) {
            is FileGate.Always -> {
                held
            }

            is FileGate.Pin -> {
                season.pins.pins[gate.id]?.episode
            }

            is FileGate.Point -> {
                val evening = season.episodes.singleOrNull { it.number == gate.episode }
                val found = evening?.let { Anchors(season, it).at(gate.anchor, SourceRef(path, FIRST_LINE)) }
                gate.episode.takeIf { found is Outcome.Ok }
            }
        }
    return shown?.let { maxOf(it, held) }
}

private const val FIRST_LINE = 1
