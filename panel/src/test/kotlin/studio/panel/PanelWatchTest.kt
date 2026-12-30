package studio.panel

import org.junit.Test
import studio.engine.session.Intent
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** `21+12` : he puts the phone away at that hour of the day and takes it up again after so many hours. */
private const val NO_STOPS = "21+1 22+4 0+13 1+22 22+11"
private const val ONE_DAY = "21+12 8+24 0+47"
private const val LONGER = "21+40 12+500"

private const val FIRST_ANSWER = """"interaction":1,"option":0"""
private const val OTHER_ANSWER = """"interaction":1,"option":1"""
private const val HOURS_AWAY = 14L
private const val SECOND_QUESTION = 1
private const val EARLIER = 48
private const val LAST_SAID = 56

/** Between the two lies only the screen that locks, which is no line in a chat. */
private const val LINE_BEFORE = 54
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

    /** A clue that he picks up lands under the open question, just where the reply to a wrong answer would stand. */
    @Test
    fun aCluePickedUpAtAnOpenQuestionIsNoMiss() {
        val kept = Kept()
        val offered: (EpisodePack) -> EpisodePack = { pack ->
            pack.with(ops = pack.ops.map { if (it is Op.Grant) it.copy(mode = GrantMode.MANUAL) else it })
        }
        MiniPhone(kept, change = offered).use {
            it.playAll("""{"type":"pin","pin":"P01"}""")
            assertEquals(emptyList(), kept.records)
            assertNotNull(it.state.interaction)
            it.playAll(FIRST_CHAT)
        }
        assertEquals(listOf("solved 6"), kept.briefs(" 6"))
    }

    /** The practice title has no listed answer that is wrong and leaves its question open, so one is made here. */
    @Test
    fun aWrongListedAnswerSaysWhichOneItWas() {
        val kept = Kept()
        val again = """{"type":"choose",$FIRST_ANSWER}"""
        MiniPhone(kept) { it.asksAgain(SECOND_QUESTION) }.use {
            it.playAll(FIRST_CHAT.replace(FIRST_ANSWER, OTHER_ANSWER) + again)
        }
        assertEquals(listOf("miss 14 option 1", "solved 14"), kept.briefs(" 14"))
    }

    /** The system may end the app while he is away. What he has answered by then is not lost with it. */
    @Test
    fun anAnswerJustBeforeHeLeavesIsWrittenDown() {
        val kept = Kept()
        MiniPhone(kept).run {
            playAll(FIRST_CHAT)
            act(Intent.Play(inputs(HINT_AND_RIGHT_TIME).last()))
            val notice = state.director.notices.last()
            act(Intent.Focus(notice.context))
            assertNull(state.interaction)
            leaveFor(HOURS_AWAY)
        }
        assertEquals(listOf("solved 18"), kept.briefs(" 18"))
    }

    /** The last line of the episode, said a second time in another place: it could be either, so the line before it is named. */
    @Test
    fun wordsThatStandTwiceNameNoPlace() {
        MiniPhone(Kept()).use { phone ->
            phone.playAll(TO_THE_PROOF + PROOF_AND_PAGE)
            val pack = MiniTitle.script(phone.state.episode)
            val twice =
                pack.with(
                    ops =
                        pack.ops.mapIndexed { at, op ->
                            if (at ==
                                EARLIER
                            ) {
                                pack.ops[LAST_SAID]
                            } else {
                                op
                            }
                        },
                )
            assertEquals(LAST_SAID, ShownLine { pack }.of(phone.state)?.line)
            assertEquals(LINE_BEFORE, ShownLine { twice }.of(phone.state)?.line)
        }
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
