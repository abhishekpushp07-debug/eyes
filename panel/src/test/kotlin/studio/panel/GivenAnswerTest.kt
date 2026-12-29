package studio.panel

import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.SeasonId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Resolution
import studio.script.model.story.CaseTable
import studio.script.model.story.Mark
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val FIRST = 1
private const val PICTURE = 3
private const val PROOF = 5

/** Two answers, both of them right. */
private const val RECEIPT = 0

/** What is certain when the screen does not say it: often nothing. The words are those of the practice title. */
class GivenAnswerTest {
    private val pack = MiniTitle.script(EpisodeKey(MiniTitle.id, SeasonId("s1"), FIRST))
    private val nextLine = Item.Narration(FIRST, null, persistentListOf("The lamp over the gate goes out."))
    private val right = GivenAnswer(ChoiceResult.RIGHT, RECEIPT)

    private fun EpisodePack.after(
        question: Int,
        reply: Item? = nextLine,
        gone: Boolean = true,
    ) = given(question, reply, gone)

    @Test
    fun whatTheScreenNamesIsCertainAtOnce() {
        val hisLabel = Item.PlayerAction(FIRST, null, "Cart B")
        val itsReply = Item.Narration(FIRST, null, persistentListOf("That's a letter."))
        for (reply in listOf(hisLabel, itsReply)) {
            assertEquals(GivenAnswer(ChoiceResult.WRONG, FIRST), pack.after(PICTURE, reply, gone = false))
        }
    }

    @Test
    fun aWrongAnswerThatLeavesItsQuestionOpenCannotHaveClosedIt() {
        assertEquals(right, pack.asksAgain(PICTURE).after(PICTURE, reply = null))
        assertNull(pack.asksAgain(PICTURE).after(PICTURE, reply = null, gone = false))
        assertNull(pack.asksAgain(PICTURE, Resolution.COMMIT).after(PICTURE, reply = null))
    }

    @Test
    fun whereEveryAnswerIsRightItNeedNotBeNamed() {
        assertEquals(right.copy(option = null), pack.after(RECEIPT, reply = null))
        assertNull(pack.after(RECEIPT, reply = null, gone = false), "it may only be about to go")
        assertNull(pack.waitsBriefly(RECEIPT, onTimeout = null).after(RECEIPT, reply = null), "his time ran out")
        assertNull(pack.anyAnswerIsRight(RECEIPT, Resolution.OPTIONAL).after(RECEIPT, reply = null), "he let it be")
    }

    /** He can read in his own file what is written about him, and the story does not tell him yet. */
    @Test
    fun aSealedAnswerIsNotToldBeforeItsEnvelopeOpens() {
        val seal = CaseTable.Seal("gate", PICTURE, listOf(Mark.Reached(FIRST, PROOF)))
        val table = CaseTable.TABLE
        val sealed = pack.withTables(mapOf(table.name to table.encode(CaseTable(listOf(seal)))))
        val hisLabel = Item.PlayerAction(FIRST, null, "Cart B")
        assertNotNull(pack.after(PICTURE, hisLabel, gone = false))
        assertNull(sealed.after(PICTURE, hisLabel, gone = false))
        assertNotNull(sealed.after(RECEIPT, reply = null), "the others are told as ever")
    }

    /** A proof closes too when his tries are used up. */
    @Test
    fun aProofThatNobodyNamesSaysNothing() {
        for (resolve in listOf(Resolution.RETRY, Resolution.PATIENCE, Resolution.OPTIONAL)) {
            assertNull(pack.anyAnswerIsRight(PROOF, resolve).after(PROOF, reply = null), "$resolve")
        }
        val once = pack.anyAnswerIsRight(PROOF, Resolution.COMMIT)
        assertEquals(right.copy(option = null), once.after(PROOF, reply = null))
    }
}
