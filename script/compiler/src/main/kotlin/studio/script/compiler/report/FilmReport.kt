package studio.script.compiler.report

import studio.kernel.ContactId
import studio.script.compiler.CheckedSeason
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.Cast
import studio.script.model.story.CallReel
import studio.script.model.story.CallScript

private const val SECOND = 1_000L
private const val NOTHING = 0L

/** What has to be filmed, one line for each call. Empty for a title that shows no face. */
internal fun filmReport(
    cast: Cast,
    me: ContactId,
    seasons: List<CheckedSeason>,
): Map<String, String> {
    val lines = seasons.flatMap { it.episodes }.flatMap { it.film(cast, me) }
    return if (lines.isEmpty()) emptyMap() else mapOf("film" to lines.joinToString("\n"))
}

private fun LoweredEpisode.film(
    cast: Cast,
    me: ContactId,
): List<String> =
    CallScript.of(cast, pack).mapNotNull { call ->
        val clips =
            call.video
                ?.pieces
                .orEmpty()
                .distinctBy { it.clip }
        if (clips.isEmpty()) return@mapNotNull null
        val name = cast.contacts.first { it.id == call.call.with }.name
        val place = "${pack.header.season} e${pack.header.episode} $name, line ${sources.refs[call.opensAt].line}"
        val road = CallReel(pack, call, me).spokenMs()
        val all = clips.sumOf { it.lengthMs }.seconds()
        val open = clips.count { it.lengthMs == NOTHING }.takeIf { it > NOTHING }?.let { ", $it without a length" }
        "$place: ${road.first.seconds()} to ${road.last.seconds()} seconds of film on a road, " +
            "$all seconds in ${clips.size} clips" + open.orEmpty()
    }

/** Whole seconds, and never less than there are. */
private fun Long.seconds(): Long = (this + SECOND.dec()) / SECOND
