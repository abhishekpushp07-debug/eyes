package studio.script.compiler.check

import studio.kernel.PhoneId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.Turn
import studio.script.compiler.sem.StoryNote
import studio.script.model.ContactKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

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

    /** What each phone has shown in the chapters before, the latest first. */
    private val past = mutableMapOf<PhoneId, List<Shown>>()

    /** The chapters come in their order. */
    fun check(
        scene: PhoneScene,
        lowered: LoweredEpisode,
    ): List<Problem> {
        // An old message under a date of its own came back then, whenever it is read.
        val old =
            lowered.sources.refs.filterIndexedTo(mutableSetOf()) { pc, _ ->
                (lowered.pack.ops[pc] as? Op.Say)?.meta?.dated == true
            }
        val rows =
            lowered.sources.refs.mapIndexedNotNull { pc, ref ->
                val turn = scene.turn(ref) ?: return@mapIndexedNotNull null
                times[ref]?.takeIf { ref !in old }?.let { Shown(lowered.pack, pc, turn, ref, it) }
            }
        val blocks =
            scene.episode.story
                .notes<StoryNote.Away>()
                .associate { scene.turn(it.note.ref)?.note to it.note.ref }
        return rows
            .groupBy { it.turn.note }
            .mapNotNull { (note, own) ->
                val opening =
                    listOfNotNull(note.ref, blocks[note]).mapNotNull { ref ->
                        times[ref]?.let { Place(ref, it) }
                    }
                val first = opening.map { own.first() to it }
                // After an `% END` a phone goes on without a note of its own.
                (first + own.map { it to Place(it.ref, it.at) }).firstNotNullOfOrNull { (row, place) ->
                    early(place, row, rows)
                }
            }.also {
                for ((phone, shown) in rows.groupBy { it.turn.device.id }) {
                    past[phone] = (past[phone].orEmpty() + shown).sortedByDescending { it.at }
                }
            }
    }

    private fun early(
        place: Place,
        row: Shown,
        rows: List<Shown>,
    ): Problem? {
        val at = place.at
        val here =
            rows
                .filter {
                    it.pc < row.pc && it.at > at && it.turn.device == row.turn.device &&
                        it.turn.note != row.turn.note
                }.sortedByDescending { it.at }
        val before = past[row.turn.device.id].orEmpty().asSequence().takeWhile { it.at > at }
        val last = (here.asSequence() + before).find { meet(it, row) } ?: return null
        val message =
            "This phone has already shown ${last.at.clock} of ${last.at.date}, in ${last.ref.file}:${last.ref.line}, " +
                "so nothing on it can begin at ${at.clock} of ${at.date}. Begin at that minute or later, write what " +
                "is older with a day in place of the minute, '${at.date} name: ...', or name a second phone of the " +
                "same owner from book/phones.toml in the note."
        return fault(ProblemCode.STORY_PHONE_CLOCK, message, place.ref)
    }

    /** Whether one road comes by both places. Where that cannot be proven, it counts as if one did. */
    private fun meet(
        first: Shown,
        then: Shown,
    ): Boolean {
        val roads = listOf(first, then).map { it.pack.guard(it.pc) }.distinct()
        if (null in roads || roads.size == ALONE || player == null) return true
        val places = listOf(first, then).map { Fact.Passed(it.pack.header.episode, it.pc) }
        val all = Roads.of(packs, places, player).getOrNull() ?: return true
        return all.at(places.last()).any { places.first() in it.facts }
    }

    /** A row in the hand of whoever holds the phone. */
    private class Shown(
        val pack: EpisodePack,
        val pc: Int,
        val turn: Turn,
        val ref: SourceRef,
        val at: StoryInstant,
    )

    private class Place(
        val ref: SourceRef,
        val at: StoryInstant,
    )

    private companion object {
        const val ALONE = 1
    }
}
