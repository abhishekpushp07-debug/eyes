package studio.engine.sitting

import studio.engine.query.argumentMessage
import studio.engine.sitting.SittingReader.ChainVerdict
import studio.engine.sitting.SittingReader.Tender
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** He leaves the room, holds down a message in his phone and brings it back. It names its row, and the writer's words do not. */
internal class FetchedMessageTest {
    private fun exhibit(vararg words: String) =
        Round(
            move(MoveKind.EXHIBIT),
            words.map { OptionDef(it, targets = listOf(Target.Against(nobody, Target.Message(desk, it)))) },
        )

    /** What his phone hands him for the message that says [words] now. */
    private fun Bench.fetch(words: String): Target.Message? {
        val frame = session.state.value
        return (FIRST_ROW..frame.view.revealed)
            .mapNotNull { session.argumentMessage(frame, desk, it) }
            .firstOrNull { it.fragment == words }
    }

    @Test
    fun aMessageFromHisPhoneIsAPaperLikeAnyOther() =
        hearing(exhibit(CLOSED)).sit {
            val fetched = assertNotNull(fetch(CLOSED))
            assertNotNull(fetched.row, "his phone says which message he means")
            assertEquals(Tender.Sent, lay(fetched))
            val view = assertNotNull(reader.view(session.state.value))
            assertEquals("D-1", view.exhibits.single().mark)
            assertTrue(view.record.lines.any { it.mark == "D-1" && CLOSED in it.text }, "${view.record.lines}")
        }

    @Test
    fun itCanBeTheWrongPaper() =
        hearing(exhibit(CLOSED)).sit { assertEquals(Tender.Unmoved, lay(assertNotNull(fetch(NOBODY)))) }

    @Test
    fun inAChainItIsAVoiceLikeAnyOther() {
        val paper = Target.Line(register, SECOND)
        val proofs = SetOf(setOf(paper, Target.Message(desk, CLOSED)), PAIR)
        val chain =
            Round(
                move(MoveKind.CHAIN).copy(voices = PAIR),
                listOf(OptionDef("Both", targets = listOf(Target.Against(nobody, proofs)))),
            )
        hearing(chain).sit {
            val hers = listOf(CLOSED, NOBODY).map { assertNotNull(fetch(it)) }
            val twice = ChainVerdict.SameVoice(FIRST, SECOND, "Nell")
            assertEquals(Tender.Refused(twice), lay(*hers.toTypedArray()))
            assertEquals(Tender.Sent, lay(paper, hers.first()))
        }
    }

    /** She writes the message anew while it lies on his table. The paper is what stands there now, and the old one is gone. */
    @Test
    fun aMessageThatWasChangedIsThePaperItIsNow() {
        val edit = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to "Nell", "text" to EIGHT)), at("10:03"))
        evening(edit, exhibit("Never."), exhibit(CLOSED, EIGHT)).sit {
            assertNull(fetch(CLOSED))
            val fetched = assertNotNull(fetch(EIGHT))
            play(Input.Choose(FIRST, FIRST))
            assertEquals(Tender.Gone, lay(fetched.copy(fragment = CLOSED, row = CLOSED_ROW)))
            assertEquals(Tender.Sent, lay(fetched))
            assertEquals(listOf(SECOND), chosen(SECOND))
            val written = assertNotNull(reader.view(session.state.value)).record.lines.last { it.mark != null }
            assertTrue(EIGHT in written.text, "The record says what he laid down: ${written.text}")
        }
    }

    /** Paper and ink: what she writes later changes the chat, and nothing on the record. */
    @Test
    fun theRecordKeepsTheWordsHeLaidDown() {
        fun later(words: String) = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to "Nell", "text" to words)), at("10:05"))

        fun changes(
            words: String,
            then: String,
        ): Round {
            val shown = listOf(Target.Against(nobody, Target.Message(desk, words)))
            return Round(
                move(MoveKind.EXHIBIT),
                listOf(OptionDef(words, targets = shown, outcome = listOf(later(then)))),
            )
        }
        hearing(changes(CLOSED, then = KIT), changes(KIT, then = "Theo came.")).sit {
            assertEquals(Tender.Sent, lay(assertNotNull(fetch(CLOSED))))
            assertEquals(Tender.Sent, lay(assertNotNull(fetch(KIT))))
            assertNull(fetch(KIT))
            val marked = assertNotNull(reader.view(session.state.value)).record.lines.filter { it.mark != null }
            assertEquals(listOf("D-1", "D-2"), marked.map { it.mark })
            assertTrue(KIT in marked.last().text, marked.last().text)
        }
    }

    @Test
    fun aMessageThatWasTakenDownIsGone() =
        evening(Op.Sys(SysEvent(Edit.DELETED), at("10:03")), exhibit(CLOSED)).sit {
            assertNull(fetch(CLOSED))
            for (row in listOf(CLOSED_ROW, null)) {
                assertEquals(Tender.Gone, lay(Target.Message(desk, CLOSED, row)), "$row")
            }
            assertTrue(sent.isEmpty())
        }

    /** Two people say the same. Which of them he holds is told by its row, and it is her voice or the other's. */
    @Test
    fun twoMessagesWithTheSameWordsAreTwoPapers() {
        val chain =
            Round(
                move(MoveKind.CHAIN).copy(voices = PAIR),
                listOf(OptionDef("Both", targets = listOf(Target.Against(nobody, both(CLOSED, NOBODY))))),
            )
        hearing(chain, before = listOf(says(chair, CLOSED, "10:03"))).sit {
            val frame = session.state.value
            val same = (FIRST_ROW..frame.view.revealed).mapNotNull { session.argumentMessage(frame, desk, it) }
            val (hers, his) = same.filter { it.fragment == CLOSED }
            assertNotEquals(hers, his)
            assertEquals(Tender.Refused(ChainVerdict.TooFew(SECOND)), lay(his))
            assertNotEquals<Tender>(Tender.Refused(ChainVerdict.SameVoice(FIRST, SECOND, "Nell")), lay(hers, his))
        }
    }

    /** The writer's words name no row. Of two who say the same, the room takes the first, as the story does. */
    @Test
    fun wordsWithoutARowAreThoseOfTheFirstWhoSaidThem() {
        val proofs = SetOf(setOf(Target.Message(desk, CLOSED), Target.Message(desk, NOBODY)), PAIR)
        val chain = listOf(OptionDef("Both", targets = listOf(Target.Against(nobody, proofs))))
        val round = Round(move(MoveKind.CHAIN).copy(voices = PAIR), chain)
        hearing(round, before = listOf(says(chair, CLOSED, "10:03"))).sit {
            val twice = ChainVerdict.SameVoice(FIRST, SECOND, "Nell")
            assertEquals(Tender.Refused(twice), lay(Target.Message(desk, CLOSED), Target.Message(desk, NOBODY)))
        }
    }

    @Test
    fun aChatInWhichNobodyWroteIsNoPaper() =
        hearing(exhibit(CLOSED)).sit { assertEquals(Tender.Gone, lay(Target.Thread(ThreadId("nowhere")))) }

    /** The row says which message he means. Right words on the row of another one are not what he holds. */
    @Test
    fun aRowOfAnotherMessageIsNotTheMessage() =
        hearing(exhibit(CLOSED)).sit {
            val other = assertNotNull(fetch(NOBODY)).row
            assertEquals(Tender.Gone, lay(Target.Message(desk, CLOSED, other)))
        }

    @Test
    fun aRowOfProofsWithOneThatIsGoneIsNotWeighed() {
        val proofs = SetOf(setOf(Target.Line(register, SECOND), Target.Message(desk, CLOSED)), PAIR)
        val chain = listOf(OptionDef("Both", targets = listOf(Target.Against(nobody, proofs))))
        hearing(Round(move(MoveKind.CHAIN).copy(voices = PAIR), chain)).sit {
            assertEquals(Tender.Gone, lay(Target.Line(register, SECOND), Target.Message(desk, EIGHT)))
        }
    }

    /** Two questions ask for the same message in other words of it. It is one paper and has one number. */
    @Test
    fun oneMessageHasOneNumberWhicheverOfItsWordsAreAskedFor() =
        hearing(exhibit("I closed"), exhibit("closed at six")).sit {
            repeat(PAIR) { assertEquals(Tender.Sent, lay(assertNotNull(fetch(CLOSED)))) }
            assertEquals(listOf("D-1"), assertNotNull(reader.view(session.state.value)).exhibits.map { it.mark })
        }

    private fun both(vararg words: String) = SetOf(words.map { Target.Message(desk, it) }.toSet(), PAIR)

    private fun evening(
        change: Op,
        vararg rounds: Round,
    ) = hearing(
        *rounds,
        before = listOf(change),
        tables =
            mapOf(
                EditTable.TABLE.name to
                    EditTable.TABLE.encode(EditTable(listOf(Edit(line(CHANGE), line(CLOSED_LINE))))),
            ),
    )

    private companion object {
        const val CLOSED = "I closed at six."
        const val NOBODY = "Nobody came."
        const val EIGHT = "I closed at eight."
        const val KIT = "Kit came."
        const val FIRST = 0
        const val SECOND = 1
        const val PAIR = 2
        const val FIRST_ROW = 1

        /** The line of the script that says it, the line that changes it, and the row it stands in. */
        const val CLOSED_LINE = 2
        const val CHANGE = 4
        const val CLOSED_ROW = 2
    }
}
