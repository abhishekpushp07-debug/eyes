package studio.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** A robot answers from a file only when the player can open it, and says on which road he comes without his proof. */
@Suppress("MagicNumber")
internal class ProofInHandTest : TwoEvenings() {
    @Test
    fun aFileThatOpensOneLineBelowTheQuestionIsNoHelp() {
        val late = play(AT_LINE, "$HELLO\n$FIND\n$LIST")
        assertEquals(listOf(still, emptyMap()), late.stops)
        val told = late.found.single()
        assertEquals("s1.e1:4 comes before its proof in 20 of 20 seasons, first on the only way there", told.sentence())
        assertEquals(emptyList(), told.always)
        val good = play(AT_LINE, "$HELLO\n$LIST\n$FIND")
        assertEquals(listOf(ended, ended), good.stops)
        assertEquals(listOf(AskedProof("s1.e1:5", 20, listOf(1), 0, null)), good.proofs.flatten())
    }

    @Test
    fun whoTookTheOtherWayTheEveningBeforeStandsStillAndHisRoadIsTold() {
        val branch = "$HELLO\n$WAY\n% IF LEFT | Left\n$LIST\n% END"
        val season = play(AT_LINE, branch, FIND)
        assertEquals(ended, season.stops.first())
        assertEquals(setOf(Stop.ENDED, Stop.SOFT_LOCK), season.stops.last().keys)
        val told = season.found.single()
        assertEquals(season.stops.last()[Stop.SOFT_LOCK], told.without)
        assertEquals("s1.e2:3" to listOf("s1.e1:4, answer 2"), told.place to told.road)
        assertEquals(listOf(ended, ended), play(AT_LINE, "$HELLO\n$LIST", FIND).stops)
    }

    @Test
    fun aFileThatComesWithAPinNeedsThePin() {
        val pin = "+ P01 | The list | Who has a key."
        assertEquals(ended, play("'P01'", "$HELLO\n$pin\n$FIND").stops.first())
        assertEquals(ended, play("'P01'", "$HELLO\n$pin", FIND).stops.last())
        assertEquals(still, play("'P01'", "$HELLO\n$FIND\n$pin").stops.first())
    }

    /** A paper that he left lying was within his reach. He stands still all the same, and that is told as what it is. */
    @Test
    fun aPaperThatHeLeftLyingWasNoSecret() {
        val pin = "+ P01 | The list | Who has a key."
        val taken = "[[pin]]\nid = \"P01\"\nsource = 'message(nell, \"Look at\")'\ngrant = \"manual\"\n"
        val season = play("'P01'", "$HELLO\n$pin\n$WAY", FIND, papers = PAPERS + taken)
        assertEquals(setOf(Stop.ENDED, Stop.SOFT_LOCK), season.stops.last().keys)
        assertEquals(emptyList(), season.found)
    }

    @Test
    fun aLockThatStayedShutHidesWhatLiesBehindIt() {
        val lock = "? UNLOCK · What opens it?\n- [ok] The day => It opens. {OPEN}\n- [x] Leave it => Not now."
        val inside = play("'always'", "$MOVED\n$lock\n% IF OPEN | Open\n$FIND\n% END", binding = ASK + LOCK)
        assertEquals(ended, inside.stops.first())
        // Nobody would get on from there, so no such chapter is made (writer-3).
        val refused = assertFailsWith<AssertionError> { play("'always'", "$MOVED\n$lock\n$FIND", binding = ASK + LOCK) }
        assertTrue("shed can have stayed shut here" in refused.message.orEmpty(), refused.message)
        // A clock ends the question for him, and still the robot knows that the paper lay behind the lock.
        val timed = ASK.replace("\"retry\"", "\"commit\"\ndeadline = 60") + "onTimeout = true\n"
        val behind = play("'always'", "$MOVED\n$lock\n$FIND", binding = timed + LOCK)
        assertEquals(ended, behind.stops.first())
        assertEquals(listOf("s1.e1:4, answer 2"), behind.found.single().road)
    }

    /** He may pass with a wrong answer, and still nobody told him the right one. */
    @Test
    fun aQuestionThatTakesAnyAnswerIsFoundToo() {
        val season = play(AT_LINE, "$HELLO\n$FIND\n$LIST", binding = ASK.replace("retry", "commit"))
        assertEquals(20, season.found.single().without)
    }
}
