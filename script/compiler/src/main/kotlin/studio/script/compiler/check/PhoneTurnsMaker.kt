package studio.script.compiler.check

import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.SameMessages
import studio.script.compiler.resolve.LaidBefore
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
            val old = earlier(phones, tree.story, episode, LaidBefore(tree, input.tree.resolved.times))
            val away = (away(phones, tree.story, episode) + old).sortedBy { it.from }
            val turns = PhoneTurns(first.device.id, first.holder, away, copies)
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

    /** Each run of lines from an earlier day that no block holds. */
    private fun earlier(
        phones: PhoneCast,
        notes: StoryNotes,
        episode: LoweredEpisode,
        laid: LaidBefore,
    ): List<PhoneTurns.Away> {
        val refs = episode.sources.refs
        val rows =
            episode.pack.ops.indices
                .filter { laid.ofEarlierDay(refs[it]) && !laid.inBlock(refs[it]) }
        return rows.filter { it.dec() !in rows }.mapNotNull { first ->
            val phone = phones.turnAt(notes, refs[first].line)?.device?.id ?: return@mapNotNull null
            PhoneTurns.Away(phone, first, generateSequence(first) { it.inc() }.takeWhile(rows::contains).last())
        }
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
