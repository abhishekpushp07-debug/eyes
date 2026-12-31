package studio.sim

import studio.engine.paper.Papers
import studio.engine.query.submitAnswer
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.PAPERS
import studio.sim.PaperEvening.BARS
import studio.sim.PaperEvening.FORMS
import studio.sim.PaperEvening.ORDER
import studio.sim.PaperEvening.answer
import studio.sim.PaperEvening.book
import studio.sim.PaperEvening.option
import studio.sim.PaperEvening.pack
import studio.sim.PaperEvening.played
import studio.sim.PaperEvening.puts
import studio.sim.PaperEvening.said
import studio.sim.PaperEvening.slip
import studio.sim.PaperEvening.targets
import studio.sim.PaperEvening.words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What a stranger called unfair when he played it: each of these he had done and was refused, or had never learned. */
internal class PaperFairTest {
    /** He lays every mark that both papers show on the table and says what is true. Nothing that he laid there refuses him. */
    @Test
    fun whoLaysDownEveryMarkAndIsRightIsRight() {
        val sheets = checkNotNull(PAPERS.of(pack))
        played {
            repeat(FORMS.size) {
                val frame = director.state.value
                val prompt = assertNotNull(frame.interaction)
                val right = option(prompt, ChoiceResult.RIGHT)
                val proof = (right as? Target.Against)?.target as? SetOf ?: return@played
                val question = assertNotNull(Papers.question(director, frame, prompt))
                val (held, later) = listOf(question.held, question.others.single()).map { it.file }
                val all =
                    sheets
                        .getValue(held)
                        .shared(sheets.getValue(later))
                        .keys
                        .map { Target.Hotspot(later, it) }
                assertTrue(all.size > proof.items.size, "${question.form}: nothing speaks against it")
                val given = right.copy(target = SetOf(all.toSet()))
                assertTrue(director.submitAnswer(frame, Input.Submit(prompt.index, given)) { error(question.form) })
                advanceUntilIdle()
            }
        }
    }

    /** The night book says how it left as well as the night page does. Whoever puts it down is right. */
    @Test
    fun theNightBookIsTakenToo() =
        played {
            repeat(FORMS.size.dec()) { answer() }
            assertEquals(true, puts(assertNotNull(director.state.value.interaction), book))
            assertTrue(said("back door.") && !said("does not carry a parcel"))
            assertEquals(BARS, answer())
            assertTrue(said("is mine too"), "Who wrote the line by night is told")
            assertEquals(SessionStatus.EPISODE_ENDED, director.state.value.status)
        }

    /** The story speaks of a number, of a time, of another ink. What he touches for it has to be that and not its neighbour. */
    @Test
    fun whatIsTouchedIsWhatTheAnswerSpeaksOf() {
        val papers = checkNotNull(PAPERS.of(pack))

        fun found(
            form: String,
            result: ChoiceResult,
        ): String {
            val (paper, id) = targets(form).getValue(result) as Target.Hotspot
            val dents =
                papers
                    .getValue(paper)
                    .relief
                    ?.dents
                    .orEmpty()
                    .map { it.id to it.text }
            val layers =
                papers
                    .getValue(paper)
                    .layers
                    ?.layers
                    .orEmpty()
                    .map { it.id to "${it.kind}" }
            return (dents + layers).toMap().getValue(id)
        }
        val seen = listOf("light", "layers").flatMap { form -> ORDER.map { found(form, it) } }
        assertEquals(listOf("No 3864", "at 18:30", "SECOND_INK", "WATERMARK"), seen)
        assertTrue(words("slip").any { "number 3864" in it }, "The number of the slip and of the pad are one")
    }
}
