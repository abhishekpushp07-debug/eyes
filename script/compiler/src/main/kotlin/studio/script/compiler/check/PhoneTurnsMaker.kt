package studio.script.compiler.check

import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.StoryNotes
import studio.script.model.ir.Op
import studio.script.model.story.PhoneTurns

/** With which phone each episode begins, and which of its operations came to a phone while it lay somewhere else. */
internal object PhoneTurnsMaker : TableMaker {
    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val phones = input.source.phones ?: return
        val trees = input.tree.episodes.associateBy { it.number }
        for (episode in input.episodes) {
            val number = episode.pack.header.episode
            val tree = trees.getValue(number)
            val first = tree.story.notes<StoryNote.Phone>().firstNotNullOfOrNull { phones.turn(it.note) } ?: continue
            val copies = copies(SameMessages(tree, input.tree.resolved.contexts), episode)
            val turns = PhoneTurns(first.device.id, first.holder, away(phones, tree.story, episode), copies)
            into.put(number, PhoneTurns.TABLE, turns)
        }
    }

    private fun away(
        phones: PhoneCast,
        notes: StoryNotes,
        episode: LoweredEpisode,
    ): List<PhoneTurns.Away> =
        notes.notes<StoryNote.Away>().mapNotNull { block ->
            val phone = phones.turnAt(notes, block.note.ref.line)?.device?.id ?: return@mapNotNull null
            val rows =
                episode.pack.ops.indices
                    .filter { episode.sources.refs[it].line in block.lines }
            if (rows.isEmpty()) null else PhoneTurns.Away(phone, rows.first(), rows.last())
        }

    /** The first copy in the episode and each that comes again. */
    private fun copies(
        same: SameMessages,
        episode: LoweredEpisode,
    ): List<PhoneTurns.Copy> =
        same.copies.groupBy { it.id }.values.flatMap { all ->
            val refs = all.map { it.message.ref }
            val rows =
                episode.pack.ops.indices.filter {
                    episode.pack.ops[it] is Op.Say &&
                        episode.sources.refs[it] in refs
                }
            rows.zipWithNext { _, again -> PhoneTurns.Copy(rows.first(), again) }
        }
}
