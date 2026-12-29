package studio.panel

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `21+12` : he puts the phone away at that hour of the day and takes it up again after so many hours. */
private const val NO_STOPS = "21+1 22+4 0+13 1+22 22+11"
private const val ONE_DAY = "21+12 8+24 0+47"
private const val LONGER = "21+40 12+500"

private const val TO_THE_PROOF = FIRST_CHAT + HINT_AND_RIGHT_TIME + PICTURES_AND_SEARCH

/** Two messages he saved himself. Neither is the proof that was asked for, and each costs one of three tries. */
private const val TWO_WRONG_PROOFS = """
    {"type":"save","thread":"nell","seq":9}
    {"type":"present","interaction":5,"pin":"saved:nell:9:1"}
    {"type":"save","thread":"nell","seq":14}
    {"type":"present","interaction":5,"pin":"saved:nell:14:1"}
"""
private const val LAST_WRONG_PROOF = """{"type":"present","interaction":5,"pin":"P02"}"""
private const val RIGHT_PROOF = """{"type":"present","interaction":5,"pin":"P03"}"""
private const val SET_ASIDE = """{"type":"dismiss","interaction":5}"""

class PanelWatchTest {
    private fun Kept.briefs(line: String) = records.map { it.brief() }.filter { line in it }

    private fun proof(lines: String): List<String> {
        val kept = Kept()
        MiniPhone(kept).use { it.playAll(TO_THE_PROOF + lines) }
        return kept.briefs(" 44")
    }

    /** The records of somebody who goes away in the middle of an episode. */
    private fun away(pause: String): List<String> {
        val (from, hours) = pause.split('+').map(String::toLong)
        val kept = Kept()
        kept.hour = from * HOUR_MS
        MiniPhone(kept).run {
            playAll(FIRST_CHAT)
            leaveFor(hours)
        }
        MiniPhone(kept).close()
        return kept.briefs(" 18")
    }

    @Test
    fun aNightIsAStopAndALunchBreakIsNone() {
        for (pause in NO_STOPS.split(' ')) assertEquals(listOf("left 18"), away(pause), pause)
        for (pause in ONE_DAY.split(' ')) assertEquals(listOf("left 18", "stop 18 day"), away(pause), pause)
        for (pause in LONGER.split(' ')) assertEquals(listOf("left 18", "stop 18 longer"), away(pause), pause)
    }

    @Test
    fun twoMissesAndOneHintAreOneQuestionRescuedByHintOne() {
        val kept = Kept()
        MiniPhone(kept).use { it.playAll(FIRST_CHAT + TWO_WRONG_TIMES + HINT_AND_RIGHT_TIME) }
        assertEquals(listOf("miss 18 tool", "miss 18 tool", "solved 18 hint 1"), kept.briefs(" 18"))
    }

    @Test
    fun afterTheLastLineThereIsNoStop() {
        val kept = Kept()
        MiniPhone(kept).use {
            it.playAll(TO_THE_PROOF + PROOF_AND_PAGE)
            assertNull(it.watch.leave())
        }
        assertEquals("finished 56", kept.records.last().brief())
        assertEquals(emptyList(), kept.briefs("left"))
    }

    @Test
    fun aProofThatIsUsedUpOrSetAsideIsNeverCalledSolved() {
        val wrong = "miss 44 proof"
        assertEquals(listOf(wrong, wrong, wrong), proof(TWO_WRONG_PROOFS + LAST_WRONG_PROOF))
        assertEquals(listOf(wrong, wrong, "solved 44"), proof(TWO_WRONG_PROOFS + RIGHT_PROOF))
        assertEquals(listOf(wrong, wrong), proof(TWO_WRONG_PROOFS + SET_ASIDE))
        assertEquals(emptyList(), proof(SET_ASIDE))
    }

    @Test
    fun whatHasNoPlaceIsNotWrittenDown() {
        val records = mutableListOf<PanelRecord>()
        val watch = PanelWatch(emptyList(), { null }, { PanelNow(PanelDay(HOUR_MS.toInt()), HOUR_MS) }, records::add)
        MiniPhone(Kept()).use { phone ->
            watch.see(phone.state)
            inputs(FIRST_CHAT).forEach {
                phone.play(it)
                watch.see(phone.state)
            }
        }
        assertNull(watch.leave())
        assertEquals(emptyList(), records)
    }
}
