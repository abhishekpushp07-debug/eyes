package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.noteProblem

/** What came while a phone lay away: nobody lives through it, and it lies between two turns of that phone. */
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
        } + blocks.mapNotNull { place(scene, it) ?: early(input, scene, it) }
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
        val above = scene.items.takeWhile { it.ref != block.ref }.lastOrNull { it !is Item.Note || it.ref in phones }
        if (above == null || above.ref in phones) return null
        return noteProblem(
            "Put the AWAY block right under its '# PHONE:' note, above every line of this phone.",
            block.ref,
        )
    }

    /** The chat would run backwards: what stands in the block is older than what the player has read here. */
    private fun early(
        input: SeasonInput,
        scene: PhoneScene,
        block: StoryNote.Away,
    ): Problem? {
        val turn = scene.turn(block.ref) ?: return null
        val last =
            scene.items.lastOrNull { it.ref.line < turn.note.ref.line && scene.turn(it.ref)?.device == turn.device }
        val times = input.tree.resolved.times
        val down = last?.let { times[it.ref] } ?: return null
        if (times.getValue(block.ref) >= down) return null
        val message = "This phone was in the hand until ${down.clock}. Nothing could come meanwhile before that."
        return fault(ProblemCode.STORY_PHONE_CLOCK, message, block.ref)
    }
}
