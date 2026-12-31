package studio.engine.query

import studio.engine.casefile.FourDays
import studio.engine.casefile.THAT
import studio.engine.casefile.THIS
import studio.engine.casefile.drawer
import studio.engine.casefile.withRoom
import studio.engine.session.SessionState
import studio.script.model.ir.ChoiceResult
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SealSilenceTest {
    @Test
    fun aRightAndAWrongAnswerLookTheSameUntilTheDrawerOpens() {
        val days = drawer().withRoom()
        compare("tuesday", "Tarn" to "Wick") { SealWalk(days, mapOf(FourDays.DRAWER to it)) }
    }

    @Test
    fun aRightAndAWrongCaseLookTheSameUntilTheDrawerOpens() {
        val days = drawer().withRoom()
        compare("wednesday", "himself" to "another") { SealWalk(days, mapOf(FourDays.ONCE to it)) }
    }

    /** No writer gets this past the compiler, see `SealReadersTest`. Here it shows that these walks look at both places. */
    @Test
    fun aDeviceOrAHearingThatToldItWouldBeSeen() {
        val days = drawer().withRoom("SAID_T")
        val (one, other) = listOf(THIS, THAT).map { SealWalk(days, mapOf(FourDays.DRAWER to it)) }
        val closed = one.files.zip(other.files).takeWhile { (look, _) -> !look.frame.opened("tuesday") }
        val devices = closed.map { looks -> looks.toList().map { Watch.devices(it.frame).isNotEmpty() } }
        assertEquals(setOf(listOf(false, false), listOf(true, false)), devices.toSet())
        val outcomes = closed.map { looks -> looks.toList().map { it.hearing?.outcome } }
        assertEquals(setOf(listOf(null, null), listOf("Yes", "No")), outcomes.toSet())
    }

    @Test
    fun nothingEverTellsWhatTheWriterThoughtOfIt() {
        for (proof in listOf(false, true)) {
            val (right, wrong) =
                listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG).map { mark ->
                    SealWalk(drawer(listOf(mark, mark), proof), mapOf(FourDays.DRAWER to THIS, FourDays.ONCE to THAT))
                }
            assertEquals(right.frames.size, wrong.frames.size)
            right.frames.zip(wrong.frames).forEach { (one, other) ->
                assertEquals(emptyMap(), one.told().unlike(other.told()))
            }
            right.files.zip(wrong.files).forEach { (one, other) -> assertEquals(one.file, other.file) }
            assertEquals(right.signals, wrong.signals)
            assertEquals(CASES, right.signals.count { it == SealWalk.HELD })
        }
    }

    /** There is a sound for a paper that holds and one for a paper that does not. What he puts away unread has neither. */
    @Test
    fun aPaperThatIsPutAwayMakesNoSoundOfAProof() {
        for (mark in listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG)) {
            val walk = SealWalk(drawer(listOf(mark, mark), proof = true), mapOf(FourDays.DRAWER to THIS))
            assertEquals(emptyList(), walk.signals.filter { "proof." in it }, "$mark")
        }
    }

    /** Two walks that differ in one thing that lies in a drawer. [words] are what he says in each. */
    private fun compare(
        seal: String,
        words: Pair<String, String>,
        walk: (Int) -> SealWalk,
    ) {
        val right = walk(THIS)
        val wrong = walk(THAT)
        val closed =
            right.frames.zip(wrong.frames).takeWhile { (one, other) ->
                !one.opened(seal) && !other.opened(seal)
            }
        assertTrue(
            closed.any { (one, _) ->
                one.view.pills(StoryEvents.SEAL_CLOSED).any { it.event.fields["id"] == seal }
            },
        )
        val looks = right.files.zip(wrong.files)
        val (before, after) = looks.partition { (one, _) -> !one.frame.opened(seal) }
        assertTrue(closed.any { (one, _) -> Watch.devices(one).isNotEmpty() })
        assertTrue(before.any { (one, _) -> one.hearing?.outcome != null })
        val rooms = before.map { (one, other) -> leaves(one.hearing).unlike(leaves(other.hearing)) }
        val unlike = closed.map { (one, other) -> one.told().unlike(other.told()) }
        assertTrue(unlike.any { it.isNotEmpty() }, "his own words are on the screen, and this would see them")
        (unlike + rooms).forEach {
            assertEquals(
                emptyMap(),
                it.filterValues { (a, b) ->
                    a?.replace(words.first, words.second) != b
                },
            )
        }
        assertEquals(right.signals, wrong.signals)
        before.forEach { (one, other) -> assertEquals(one.file, other.file) }
        assertTrue(after.first().let { (one, other) -> one.file != other.file })
        val names =
            closed
                .last()
                .first
                .told()
                .size
        System.out.appendLine("$seal: ${closed.size} frames, ${before.size} files, $names names")
    }

    private companion object {
        /** Two on the third day. */
        const val CASES = 2
    }

    private fun SessionState.opened(seal: String) =
        view.pills(StoryEvents.SEAL_OPENED).any { it.event.fields["id"] == seal }
}
