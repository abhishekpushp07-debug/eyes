package studio.script.compiler.resolve

import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.sem.StoryNote

/**
 * What lay on a phone before the player took it up: every line of an AWAY block, and every line of an earlier day. Nobody
 * waits for it, it makes no sound, and on somebody else's phone it costs nothing until he opens it himself.
 */
internal class LaidBefore(
    episode: SeasonEpisode,
    private val times: Map<SourceRef, StoryInstant>,
) {
    private val notes = episode.story
    private val blocks = notes.notes<StoryNote.Away>().map { it.lines }
    private val today = episode.ast?.date

    fun holds(ref: SourceRef): Boolean = inBlock(ref) || ofEarlierDay(ref)

    fun inBlock(ref: SourceRef): Boolean = blocks.any { ref.line in it }

    fun ofEarlierDay(ref: SourceRef): Boolean {
        val phone = notes.phoneAt(ref.line) ?: return false
        val taken = times[phone.note.ref]?.date ?: today ?: return false
        return times[ref]?.let { it < StoryInstant(taken, StoryClock(MIDNIGHT)) } == true
    }

    private companion object {
        const val MIDNIGHT = 0
    }
}
