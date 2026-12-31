package studio.engine.sitting

import studio.engine.sitting.SittingReader.Tender
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which sentence is meant, and whose turn it is, where there are two of each. */
internal class TenderOrderTest {
    private val paper = Target.Line(register, TOP)
    private val asksForHome =
        Round(move(MoveKind.EXHIBIT), listOf(OptionDef("Home", targets = listOf(Target.Against(home, paper)))))

    /** She says two things in one breath. The paper is put to the one that somebody asks about. */
    @Test
    fun aSentenceMayHoldTwoClaims() {
        val both = listOf(says(nell, "Nobody came, and I was at home.", "10:03"))
        hearing(asksForHome, before = both).sit {
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(home, (sent.single().target as Target.Against).claim)
        }
    }

    /** The row that begins later in the story counts, wherever it stands in the file. */
    @Test
    fun theLaterFloorCounts() {
        val said = listOf(says(nell, "I was at home.", "10:03"))
        val open = asksForHome.copy(resolution = Resolution.OPTIONAL, next = says(ash, "One moment."))
        hearing(open, before = said, floor = nell, later = ash).sit { assertEquals(Tender.Sent, lay(paper)) }
        hearing(open, before = said, floor = ash, later = nell).sit { assertEquals(Tender.OutOfTurn(nell), lay(paper)) }
    }

    private companion object {
        const val TOP = 1
    }
}
