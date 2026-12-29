package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.Turn
import studio.script.compiler.sem.StoryNote
import studio.script.model.ContactKind
import studio.script.model.ir.EpisodePack

/** What a phone has shown it has shown: nobody takes it up at an earlier minute, by whatever road the player came. */
internal class PhoneMinutes(
    input: SeasonInput,
) {
    private val packs = input.episodes.map { it.pack }
    private val times = input.tree.resolved.times
    private val player =
        input.source.cast.contacts
            .find { it.kind == ContactKind.ME }
            ?.id

    fun check(
        scene: PhoneScene,
        lowered: LoweredEpisode,
    ): List<Problem> {
        val rows =
            lowered.sources.refs.mapIndexedNotNull { pc, ref ->
                val turn = scene.turn(ref) ?: return@mapIndexedNotNull null
                times[ref]?.let { Shown(pc, turn, it) }
            }
        val blocks =
            scene.episode.story
                .notes<StoryNote.Away>()
                .associate { scene.turn(it.note.ref)?.note to it.note.ref }
        return rows.distinctBy { it.turn.note }.mapNotNull { start ->
            val before =
                rows
                    .filter {
                        it.pc < start.pc && it.turn.device == start.turn.device
                    }.sortedByDescending { it.at }
            val places = listOfNotNull(start.turn.note.ref, blocks[start.turn.note])
            places.firstNotNullOfOrNull { early(it, start, before, lowered.pack) }
        }
    }

    private fun early(
        ref: SourceRef,
        start: Shown,
        before: List<Shown>,
        pack: EpisodePack,
    ): Problem? {
        val at = times[ref] ?: return null
        val last = before.find { it.at > at && pack.meet(it.pc, start.pc) } ?: return null
        val message =
            "This phone has already shown ${last.at.clock} of ${last.at.date}, so nothing on it can begin " +
                "at ${at.clock} of ${at.date}. Give it a later hour, or tell this on the other phone."
        return fault(ProblemCode.STORY_PHONE_CLOCK, message, ref)
    }

    /** Whether one road comes by both places. Where that cannot be proven, it counts as if one did. */
    private fun EpisodePack.meet(
        first: Int,
        then: Int,
    ): Boolean {
        val roads = listOf(first, then).map(::guard).distinct()
        if (null in roads || roads.size == ALONE || player == null) return true
        val places = listOf(first, then).map { Fact.Passed(header.episode, it) }
        val all = Roads.of(packs, places, player).getOrNull() ?: return true
        return all.at(places.last()).any { places.first() in it.facts }
    }

    /** A row in the hand of whoever holds the phone. */
    private class Shown(
        val pc: Int,
        val turn: Turn,
        val at: StoryInstant,
    )

    private companion object {
        const val ALONE = 1
    }
}
