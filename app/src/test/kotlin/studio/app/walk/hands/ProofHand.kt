package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.Ways
import studio.app.walk.await
import studio.app.walk.find
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

/** Goes to the message that must be answered, attaches a proof to it and takes the proof by its title. */
internal object ProofHand : Hand {
    override val answers = setOf(Ways.PROOF)

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        val anchor = asked.question.anchor ?: throw Lost("The question belongs to no message")
        asked.goTo(anchor.thread)
        val bubble =
            asked.frame.view
                .items(
                    OpContext.InThread(anchor.thread),
                ).single { it.seq == anchor.seq } as Item.Bubble
        val said = (bubble.body as? Body.Text)?.text ?: throw Lost("The message has no words")
        val attach = asked.words.text(LexKeys.EVIDENCE_ATTACH)
        glass.act(glass.find("the message to answer") { attach in it.actions && it.tells(said) }, attach)
        glass.pause(OPENING)
        glass.take(asked)
    }

    private fun Glass.take(asked: Asked) {
        val title =
            asked.pack.pins
                .single { it.id == (asked.input as Input.Present).pin }
                .title

        fun card(): Seen? =
            shown.firstOrNull {
                Can.PRESS in it.can &&
                    it.words.any { word -> word == title || word.startsWith("$title, ") }
            }
        if (card() == null) {
            val search = asked.words.text(LexKeys.EVIDENCE_PICKER_SEARCH)
            type(
                await("the search among the proofs") { shown.firstOrNull { Can.TYPE in it.can && it.says(search) } },
                title,
            )
        }
        press(await("the proof") { card() })
    }
}
