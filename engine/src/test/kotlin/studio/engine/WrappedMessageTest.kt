package studio.engine

import studio.engine.director.Pace
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A message inside a phrase, a panel or a set is no more visible than the message alone. */
internal class WrappedMessageTest {
    private val fixture = sample()
    private val cast = fixture.first.cast
    private val live = cast.threads.first { it.kind != ThreadKind.ARCHIVE }
    private val old = cast.threads.first { it.kind == ThreadKind.ARCHIVE }
    private val line = "The lamp was off"

    private fun forms(message: Target.Message): List<Target> {
        val word = message.fragment.substringBefore(' ')
        return listOf(
            message,
            Phrase(message, word),
            Details(message),
            SetOf(setOf(message)),
            Details(Phrase(message, word)),
        )
    }

    @Test
    fun anOldChatThatWasNeverOpenedAnswersInNoForm() {
        for (tool in listOf("search", "timeline", "leak", "place")) {
            val hidden = play(tool) { frame -> frame.bubble(old.id, OLD_ROW) }
            for (form in forms(Target.Message(old.id, hidden.searchableText()))) {
                assertFalse(answers(tool, form, OLD_ROW), "$tool with a row: $form")
                assertFalse(answers(tool, form, null), "$tool without a row: $form")
            }
        }
    }

    @Test
    fun aShownMessageAnswersInEveryForm() {
        for (form in forms(Target.Message(live.id, line))) {
            assertTrue(answers("search", form, FIRST_ROW), "$form")
            if (form !is Target.Message) assertTrue(answers("search", form, null), "without a row: $form")
        }
        val unsaid = Target.Message(live.id, "Nobody has said this")
        for (form in forms(unsaid)) assertFalse(answers("search", form, null), "$form")
    }

    /** What is kept out of a message has to stand in it. What S04, S06 and S09 cut out of films, papers and feeds is their rule. */
    @Test
    fun onlyAPartOfTheRowCanBeKeptFromIt() {
        val said = Target.Message(live.id, line)
        val kept = listOf(null, Phrase(said, "lamp"), Details(said), Phrase(said, "The lamp"))
        val other = Target.Message(old.id, line)
        val refused =
            listOf(
                Phrase(Target.Message(live.id, "nobody"), "nobody"),
                Phrase(said, "nobody"),
                Phrase(other, "lamp"),
                other,
            )
        val taken =
            play("search") { frame ->
                val pack = assertNotNull(frame.view.pack)
                (kept + refused).filter { part ->
                    val step = Vm.apply(pack, frame.view.raw, Input.SavePin(live.id, FIRST_ROW, part)).getOrNull()
                    step
                        ?.world
                        ?.inventory
                        ?.playerPins
                        ?.any { it.part == part } == true
                }
            }
        assertEquals(kept, taken)
    }

    private fun answers(
        tool: String,
        target: Target,
        seq: Int?,
    ): Boolean = play(tool, target) { frame -> director.submitAnswer(frame, Input.Submit(FIRST, target, seq = seq)) {} }

    private fun SessionState.bubble(
        thread: ThreadId,
        seq: Int,
    ): Item.Bubble =
        view.raw.threads
            .getValue(thread)
            .items
            .first { it.seq == seq } as Item.Bubble

    private fun <T> play(
        tool: String,
        vararg accepted: Target,
        look: SessionClock.(SessionState) -> T,
    ): T {
        val me = cast.contacts.first { it.kind == ContactKind.ME }.id
        val targets = accepted.toList().ifEmpty { listOf(Target.Text("x")) }
        val question =
            InteractionDef(
                Presentation.TOOL,
                tool,
                Resolution.COMMIT,
                "Which?",
                null,
                listOf(OptionDef("It", targets = targets)),
            )
        val chat = OpContext.InThread(live.id)
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(live.members.first { it != me }, Body.Text(line)),
                Op.Ask(FIRST),
                Op.Lock("End", true),
            )
        return (fixture.first to EpisodePack(fixture.second.header, ops, listOf(question))).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            time.look(time.director.state.value)
        }
    }

    private companion object {
        const val FIRST = 0
        const val FIRST_ROW = 1
        const val OLD_ROW = -2
    }
}
