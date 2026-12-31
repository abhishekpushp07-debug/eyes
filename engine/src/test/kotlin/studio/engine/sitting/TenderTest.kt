package studio.engine.sitting

import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.Intent
import studio.engine.sitting.SittingReader.ChainVerdict
import studio.engine.sitting.SittingReader.Tender
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.SayMeta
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

    @Test
    fun theSamePaperBeforeAndAfterASentenceIsTwoAnswers() {
        hearing(exhibit, exhibit).sit {
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(listOf(nobody, home), sent.map { (it.target as Target.Against).claim })
            assertEquals(listOf(listOf(FIRST), listOf(SECOND)), listOf(chosen(FIRST), chosen(SECOND)))
            val record = assertNotNull(reader.view(session.state.value)).record.lines
            val put =
                listOf("Nobody came.", "I was at home.").map {
                    "D-1" to
                        "Register, “Opened at nine” · put to “$it”"
                }
            assertEquals(put, record.filter { it.mark != null }.map { it.mark to it.text })
        }
    }

    @Test
    fun theRecordNamesTheVeryThingOfSeveralThatFit() {
        val either = listOf(paper, witness).map { Target.Against(nobody, it) }
        hearing(exhibit.copy(options = listOf(against(home), OptionDef("Either", targets = either)))).sit {
            assertEquals(Tender.Sent, lay(witness))
            val view = assertNotNull(reader.view(session.state.value))
            assertEquals(
                "desk, “I closed at six.” · put to “Nobody came.”",
                view.record.lines
                    .single { it.mark == "D-1" }
                    .text,
            )
            assertEquals(witness, view.exhibits.single().item)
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
            assertEquals(Tender.Gone, lay(Target.Message(desk, "Go on.")))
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
            assertEquals(List(hidden.size) { Tender.Gone }, hidden.map { lay(it) })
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

    /** A tap in the wrong moment is nobody's mistake, whatever the paper would have been worth. */
    @Test
    fun anOldFrameIsLateAndNeverAMiss() {
        val open = exhibit.copy(resolution = Resolution.OPTIONAL, next = says(ash, "One moment."))
        val cases =
            listOf(
                Tender.Unmoved to (hearing(exhibit) to listOf(Target.File(slip))),
                Tender.OutOfTurn(nell) to (hearing(open, floor = nell) to listOf(paper)),
                Tender.Refused(ChainVerdict.TooFew(PAIR - TOP)) to (hearing(chain) to listOf(paper)),
            )
        for ((now, case) in cases) {
            val (room, items) = case
            room.sit {
                val old = session.state.value.let { it.copy(committedInputs = it.committedInputs.inc()) }
                assertEquals(now, reader.tender(session.state.value, items) { sent.add(it) })
                assertEquals(Tender.Late, reader.tender(old, items) { sent.add(it) })
                assertTrue(sent.isEmpty())
            }
        }
    }

    /** The room shows a woman in grey. That her words are Nell's is not for a refusal to say. */
    @Test
    fun aRefusalNamesNobodyWhoseSeatSaysSomethingElse() {
        val other = Target.Message(desk, "Nobody came.")
        val veiled = Op.Narrate(listOf("$ALIAS: \"You do not know me.\""))
        for ((before, name) in listOf(emptyList<Op>() to "Nell", listOf(veiled) to null)) {
            hearing(chain, before = before).sit {
                assertEquals(Tender.Refused(ChainVerdict.SameVoice(FIRST, SECOND, name)), lay(witness, other))
            }
        }
    }

    /** Nobody gave her a seat. Her name stands over both messages, so he is told whose they are. */
    @Test
    fun aRefusalNamesAlsoWhoeverHasNoSeat() {
        val same = Tender.Refused(ChainVerdict.SameVoice(FIRST, SECOND, "Nell"))
        hearing(chain) { if (it.who == nell) it.copy(who = kit) else it }.sit {
            assertEquals(same, lay(witness, Target.Message(desk, "Nobody came.")))
        }
    }

    /** The first writer stands in a chat of the past. Nobody knows her before he has the file. */
    @Test
    fun aRefusalKnowsTheFirstWriterOnceTheOldChatIsHis() {
        val key = "The key was in my bag."
        val copy = says(chair, key).copy(meta = SayMeta(forwarded = true))
        val room = hearing(chain, before = listOf(enter(second), says(nell, key), enter(desk), copy))
        val (olds, others) =
            room.title.cast.threads
                .partition { it.id == second }
        val threads =
            others + olds.map { ThreadDef(it.id, it.written, ThreadKind.ARCHIVE, it.title, it.host, it.members) }
        val without = room.title.copy(cast = Cast(room.title.cast.contacts, threads))
        val papers = assertNotNull(room.title.files)
        val chat = papers.files.first().copy(id = AssetId("chat"), source = FileContent.OldChat(second))
        val with = without.copy(files = FileDirectory(papers.folders, papers.files + chat))
        room.sit(without) { assertEquals(Tender.Unmoved, lay(witness, Target.Message(desk, key))) }
        room.sit(with) {
            val same = ChainVerdict.SameVoice(FIRST, SECOND, "Nell")
            assertEquals(Tender.Refused(same), lay(witness, Target.Message(desk, key)))
        }
    }

    @Test
    fun whoeverHasTheFloorIsNotInterrupted() {
        val open = exhibit.copy(resolution = Resolution.OPTIONAL, next = says(ash, "One moment."))
        hearing(open, floor = nell).sit {
            assertEquals(Tender.OutOfTurn(nell), lay(paper))
            assertEquals(Tender.Gone, lay(Target.File(AssetId("other"))), "what he does not hold is no turn of his")
        }
        hearing(open, floor = ash).sit { assertEquals(Tender.Sent, lay(paper)) }
        hearing(exhibit, floor = nell).sit { assertEquals(Tender.Sent, lay(paper)) }
    }

    /** That is what an objection is for. */
    @Test
    fun anObjectionBreaksIntoWhatIsSaid() {
        val waits = Round(move(MoveKind.OBJECTION), listOf(OptionDef("Object", targets = listOf(Target.File(slip)))))
        val open = waits.copy(resolution = Resolution.OPTIONAL, next = says(ash, "One moment."))
        hearing(open, floor = nell).sit { assertEquals(Tender.Unmoved, lay(Target.File(slip))) }
        val exhibit =
            open.copy(
                move = move(MoveKind.EXHIBIT),
                options = listOf(OptionDef("Slip", targets = listOf(Target.File(slip)))),
            )
        hearing(exhibit, floor = nell).sit { assertEquals(Tender.OutOfTurn(nell), lay(Target.File(slip))) }
    }

    /** The words are chosen on their card, and a paper on the table does not choose them for him. */
    @Test
    fun aPaperIsNoAnswerToAQuestionInWords() {
        val asks = listOf(OptionDef("Ask for the slip", targets = listOf(Target.File(slip))))
        val plea = Round(move(MoveKind.PLEA), asks, note = mapOf("claim" to JsonPrimitive(false)))
        hearing(plea).sit {
            assertEquals(Tender.Unmoved, lay(Target.File(slip)))
            assertTrue(sent.isEmpty())
        }
    }

    /** Kit has no seat here, so the room has no other name for Kit. */
    @Test
    fun aRefusalNamesWhoeverHasNoSeatByTheirOwnName() {
        val words = listOf("I was there.", "I saw it.")
        hearing(chain, before = words.map { says(kit, it) }).sit {
            val same = ChainVerdict.SameVoice(FIRST, SECOND, "Kit")
            assertEquals(Tender.Refused(same), lay(*words.map { Target.Message(desk, it) }.toTypedArray()))
        }
    }

    /** Whoever is told to wait has a paper to wait with. */
    @Test
    fun whatIsGoneIsGoneWhoeverSpeaks() {
        val open = exhibit.copy(resolution = Resolution.OPTIONAL, next = says(ash, "One moment."))
        hearing(open, floor = nell).sit { assertEquals(Tender.Gone, lay(Target.File(AssetId("other")))) }
    }

    /** A question that is about no sentence takes the paper as it is, whatever was said last. */
    @Test
    fun aQuestionWithoutASentenceTakesThePaperAlone() {
        val plain = OptionDef("Shown", targets = listOf(paper))
        val round = Round(move(MoveKind.EXHIBIT), listOf(plain), note = mapOf("claim" to JsonPrimitive(false)))
        hearing(round).sit {
            assertEquals(Tender.Unmoved, lay(Target.File(slip)))
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(paper, sent.single().target)
        }
    }

    /** She asks him something in words. A paper is no word, so the bench says "Go on" and the question stays open. */
    @Test
    fun aQuestionInWordsTakesNoPaper() {
        hearing(Round(move(MoveKind.QUESTION), listOf(against(nobody)))).sit {
            assertEquals(Tender.Unmoved, lay(paper))
            assertTrue(sent.isEmpty())
            play(Input.Choose(FIRST, FIRST))
            assertEquals(listOf(FIRST), chosen(FIRST))
        }
    }

    /** The phone rings while he presses. Nothing has been handed in, so nothing may look as if it had. */
    @Test
    fun aPausedEveningTakesNoPaper() {
        hearing(exhibit).sit {
            perform(Intent.Pause)
            assertEquals(Tender.Late, lay(paper))
            assertTrue(sent.isEmpty())
            perform(Intent.Resume)
            assertEquals(Tender.Sent, lay(paper))
        }
    }

    private companion object {
        const val TOP = 1
        const val PAIR = 2
        const val FIRST = 0
        const val SECOND = 1
        const val BEYOND = 9
    }
}
