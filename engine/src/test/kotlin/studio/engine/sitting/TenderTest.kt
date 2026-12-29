package studio.engine.sitting

import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class TenderTest {
    private val paper = Target.Line(register, TOP)
    private val again = Target.Line(register, TOP.inc())
    private val witness = Target.Message(desk, "I closed at six.")
    private val exhibit =
        Round(
            move(MoveKind.EXHIBIT),
            listOf(against(nobody, says(nell, "I was at home.", "10:03")), against(home), against(closed)),
        )
    private val chain =
        Round(
            move(MoveKind.CHAIN).copy(voices = PAIR),
            listOf(
                OptionDef("Both", targets = listOf(Target.Against(nobody, SetOf(setOf(paper, again, witness), PAIR)))),
            ),
        )

    private fun against(
        claim: ClaimId,
        vararg outcome: Op,
    ) = OptionDef(claim.value, targets = listOf(Target.Against(claim, paper)), outcome = outcome.toList())

    private class Bench(
        private val time: SessionClock,
    ) {
        val session = time.director
        val reader = SittingReader(session)
        val sent = mutableListOf<Input.Submit>()

        fun lay(
            vararg items: Target,
            line: Int? = null,
        ): Tender = reader.tender(session.state.value, items.toList(), line, ::deliver)

        private fun deliver(input: Input.Submit) {
            sent.add(input)
            time.perform(Intent.Play(input))
        }

        fun play(input: Input) = time.perform(Intent.Play(input))

        fun chosen(ask: Int) =
            session.world.pending
                .attempt(ask)
                .tried
                .toList()
    }

    private fun Room.sit(act: Bench.() -> Unit) =
        (title to pack).sessionClock().use { time ->
            time.perform(Intent.Unlock())
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Focus(OpContext.InThread(desk)))
            Bench(time).act()
        }

    @Test
    fun theSamePaperBeforeAndAfterASentenceIsTwoAnswers() {
        hearing(exhibit, exhibit).sit {
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(listOf(nobody, home), sent.map { (it.target as Target.Against).claim })
            assertEquals(listOf(listOf(FIRST), listOf(SECOND)), listOf(chosen(FIRST), chosen(SECOND)))
        }
    }

    @Test
    fun anEarlierLineIsMeantOnlyWhenHeSaysSo() {
        hearing(exhibit).sit {
            val lines = assertNotNull(reader.view(session.state.value)).record.lines.map { it.text }
            assertEquals(Tender.Sent, lay(paper, line = lines.indexOf("I closed at six.")))
            assertEquals(closed, (sent.single().target as Target.Against).claim)
        }
    }

    @Test
    fun aPaperThatAnswersNothingLeavesTheBenchUnmoved() {
        hearing(exhibit).sit {
            assertEquals(Tender.Unmoved, lay(Target.File(slip)))
            assertEquals(Tender.Unmoved, lay(paper, line = BEYOND))
            assertTrue(sent.isEmpty())
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(Tender.Unmoved, lay(paper))
        }
    }

    @Test
    fun theSameWrongPaperTwiceIsAMissAndNotAnError() {
        val wrong = OptionDef("Wrong", result = ChoiceResult.WRONG, targets = listOf(Target.Against(nobody, paper)))
        hearing(exhibit.copy(options = listOf(wrong, against(home)), resolution = Resolution.RETRY)).sit {
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(Tender.Unmoved, lay(paper))
        }
    }

    @Test
    fun twoProofsOfOneVoiceAreRefusedByNameAndNeverWritten() {
        hearing(chain).sit {
            val before = session.journal
            val same = ChainVerdict.SameVoice(FIRST, SECOND, "Register")
            assertEquals(Tender.Refused(same), lay(paper, again))
            assertEquals(
                Tender.Refused(ChainVerdict.SameVoice(FIRST, SECOND, "Nell")),
                lay(witness, Target.Message(desk, "Nobody came.")),
            )
            assertEquals(Tender.Refused(ChainVerdict.TooFew(PAIR - TOP)), lay(paper))
            // What he has not seen is not even weighed, or a refusal would tell whose word it is.
            assertEquals(Tender.Late, lay(Target.Message(desk, "Go on.")))
            assertTrue(sent.isEmpty())
            assertEquals(before, session.journal)
            assertEquals(Tender.Sent, lay(witness, paper))
            assertEquals(listOf(FIRST), chosen(FIRST))
        }
    }

    @Test
    fun whatHeDoesNotHoldIsNeverSent() {
        val hidden =
            listOf(
                Target.Message(desk, "Go on."),
                Target.Pin(PinId("P09")),
                Target.File(AssetId("other")),
                Target.Line(register, BEYOND),
            )
        val options = hidden.map { OptionDef("Take", targets = listOf(Target.Against(nobody, it))) }
        hearing(exhibit.copy(options = options)).sit {
            assertEquals(List(hidden.size) { Tender.Late }, hidden.map { lay(it) })
            assertTrue(sent.isEmpty())
            assertEquals(Tender.Late, reader.tender(session.state.value, emptyList(), send = { sent.add(it) }))
        }
    }

    @Test
    fun aFrameThatIsOverSendsNothing() {
        hearing(exhibit, exhibit).sit {
            val old = session.state.value
            assertEquals(Tender.Sent, lay(paper))
            val before = session.journal
            assertEquals(Tender.Late, reader.tender(old, listOf(paper)) { sent.add(it) })
            assertEquals(TOP, sent.size)
            assertEquals(before, session.journal)
        }
    }

    @Test
    fun whoeverHasTheFloorIsNotInterrupted() {
        val open = exhibit.copy(resolution = Resolution.OPTIONAL, next = says(ash, "One moment."))
        hearing(open, floor = nell).sit { assertEquals(Tender.OutOfTurn(nell), lay(paper)) }
        hearing(open, floor = ash).sit { assertEquals(Tender.Sent, lay(paper)) }
        hearing(exhibit, floor = nell).sit { assertEquals(Tender.Sent, lay(paper)) }
    }

    private companion object {
        const val TOP = 1
        const val PAIR = 2
        const val FIRST = 0
        const val SECOND = 1
        const val BEYOND = 9
    }
}
