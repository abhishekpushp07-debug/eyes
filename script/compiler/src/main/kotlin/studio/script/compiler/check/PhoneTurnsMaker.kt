package studio.script.compiler.check

import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.StoryNotes
import studio.script.model.story.PhoneTurns

/** With which phone each episode begins, and which of its operations came to a phone while it lay somewhere else. */
internal object PhoneTurnsMaker : TableMaker {
    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val phones = input.source.phones ?: return
        val stories = input.tree.episodes.associate { it.number to it.story }
        for (episode in input.episodes) {
            val number = episode.pack.header.episode
            val notes = stories.getValue(number)
            val first = notes.notes<StoryNote.Phone>().firstNotNullOfOrNull { phones.turn(it.note) } ?: continue
            into.put(number, PhoneTurns.TABLE, PhoneTurns(first.device.id, first.holder, away(phones, notes, episode)))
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
}
