package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.HIGHER
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.noteProblem

/** What came while a phone lay away: nobody lives through it. */
internal object AwayCheck {
    /** What only somebody with the phone in the hand can live through. */
    private val live =
        setOf(EventKinds.NARRATION, EventKinds.LOCATION, EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST)

    fun check(
        input: SeasonInput,
        scene: PhoneScene,
    ): List<Problem> {
        val grammar = EventGrammar(input.source.manifest)
        val lived = scene.items.filter { scene.isAway(it.ref) && needsHim(scene, grammar, it) }
        val blocks =
            scene.episode.story
                .notes<StoryNote.Away>()
                .map { it.note }
        return lived.map {
            noteProblem("Nobody sees or answers this while the phone lies away. Move it below '# AWAY END'.", it.ref)
        } + blocks.mapNotNull { place(scene, it) }
    }

    /** The player would live through what the writer meant as past. */
    fun onOnePhone(input: SeasonInput): List<Problem> =
        input.tree.episodes.flatMap { it.story.notes<StoryNote.Away>() }.map {
            val message = "Nobody lays a phone down in this title. Say above whose it is, '# PHONE: name, from 09:10'."
            fault(ProblemCode.STORY_PHONE_UNSURE, message, it.note.ref)
        }

    private fun needsHim(
        scene: PhoneScene,
        grammar: EventGrammar,
        item: Item,
    ): Boolean =
        when (item) {
            is Item.Choice, is Item.LedgerLine, is Item.Notif -> true
            is Item.Event -> grammar.classify(item.text).kind in live
            is Item.Note -> scene.notes.any { it.ref == item.ref }
            else -> false
        }

    private fun place(
        scene: PhoneScene,
        block: StoryNote.Away,
    ): Problem? {
        val phones = scene.notes.map { it.ref }
        val before = scene.items.takeWhile { it.ref != block.ref }
        val above = before.takeLastWhile { it.ref !in phones }
        // Where no note stands above it, the notes themselves say so before the clock reads its hours.
        if (above.size == before.size || above.all { it is Item.Note }) return null
        val same = above.any { scene.isAway(it.ref) }
        val message =
            if (same) {
                "This phone has its AWAY block already. Put the lines of both into one block, right under the note."
            } else {
                HIGHER
            }
        return noteProblem(message, block.ref)
    }
}
