package studio.panel

import studio.engine.director.TimePolicy
import studio.engine.session.Intent
import studio.engine.session.SessionNotice
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val NOTHING = 0
private const val ONE = 1
private const val MIDNIGHT = 0L
private val someDay = PanelDay(ONE)
private const val SECOND_EPISODE = 2
private const val SECOND_QUESTION = 1
private const val PICTURE = 3
private const val OVERNIGHT = 14L
private const val WHOLE_EPISODE = FIRST_CHAT + HINT_AND_RIGHT_TIME + PICTURES_AND_SEARCH + PROOF_AND_PAGE
private const val SOUND_OF_BOTH_CALLS = """{"type":"choose","interaction":0,"option":0}"""
private const val OTHER_ANSWER = """{"type":"choose","interaction":1,"option":1}"""
private const val WRONG_PICTURE = """
    {"type":"submit","interaction":3,"target":{"type":"hotspot","asset":"return-gate","region":"cart"}}
"""

/** What is said about an answer is true, or it is not said at all: "got past it" is never written over a wrong one. */
class PanelAnswerTest {
    private val toThePicture = FIRST_CHAT + HINT_AND_RIGHT_TIME

    private fun Kept.briefs(line: String) = records.map { it.brief() }.filter { line in it }

    private fun played(
        lines: String,
        clocks: TimePolicy = TimePolicy.Standard,
        change: (EpisodePack) -> EpisodePack,
    ): Kept = Kept().also { kept -> MiniPhone(kept, clocks, change).use { it.playAll(lines) } }

    /** Nell asks for one proof and takes the first she is given: the number helps her, the other two do not. */
    private fun givenToThePorter(pin: String): List<String> {
        val kept = Kept()
        MiniPhone(kept).use {
            it.playAll(WHOLE_EPISODE)
            it.act(Intent.StartEpisode(SECOND_EPISODE))
            it.follow()
            it.playAll(SOUND_OF_BOTH_CALLS + "\n" + """{"type":"present","interaction":1,"pin":"$pin"}""")
        }
        return kept.briefs(" 21")
    }

    @Test
    fun aWrongProofThatClosesItsQuestionIsAMiss() {
        assertEquals(listOf("solved 21"), givenToThePorter("P01"))
        assertEquals(listOf("miss 21 proof"), givenToThePorter("P02"))
        assertEquals(listOf("miss 21 proof"), givenToThePorter("P04"))
    }

    @Test
    fun aWrongAnswerThatClosesItsQuestionIsAMiss() {
        val chat =
            played(FIRST_CHAT.lines()[ONE] + "\n" + OTHER_ANSWER) { it.asksAgain(SECOND_QUESTION, Resolution.COMMIT) }
        assertEquals(listOf("miss 14 option 1"), chat.briefs(" 14"))
        val tool = played(toThePicture + WRONG_PICTURE) { it.asksAgain(PICTURE, Resolution.COMMIT) }
        assertEquals(listOf("miss 40 tool"), tool.briefs(" 40"))
    }

    /** Right or wrong: whoever opens his own page before the envelope does reads nothing there about his answer. */
    @Test
    fun aSealedAnswerIsNotOnHisPage() {
        val open: (EpisodePack) -> EpisodePack = { it.asksAgain(SECOND_QUESTION, Resolution.COMMIT) }
        val first = FIRST_CHAT.lines()[ONE] + "\n"
        val right = FIRST_CHAT.lines()[ONE.inc()]
        for ((answer, told) in listOf(right to "solved 14", OTHER_ANSWER to "miss 14 option 1")) {
            assertEquals(listOf(told), played(first + answer, change = open).briefs(" 14"))
            val sealed = played(first + answer) { open(it).sealed(SECOND_QUESTION) }
            assertEquals(listOf("solved 6"), sealed.records.map { it.brief() })
        }
    }

    /** The clock runs out by itself, and the story chooses for him or goes on without him. He did nothing at all. */
    @Test
    fun aQuestionThatRanOutOfTimeWasNotAnswered() {
        for (instead in listOf(null, NOTHING, ONE)) {
            val late = played(FIRST_CHAT.lines()[ONE]) { it.waitsBriefly(SECOND_QUESTION, instead) }
            assertEquals(listOf("solved 6"), late.briefs(" "), "$instead")
        }
        val inTime = played(FIRST_CHAT, TimePolicy.Untimed) { it.waitsBriefly(SECOND_QUESTION, ONE) }
        assertEquals(listOf("solved 14"), inTime.briefs(" 14"))
    }

    @Test
    fun aRightAnswerIsNotLostWhenHeLeavesBeforeTheStoryGoesOn() {
        val kept = Kept()
        MiniPhone(kept).run {
            playAll(FIRST_CHAT + TWO_WRONG_TIMES)
            inputs(HINT_AND_RIGHT_TIME).forEach { act(Intent.Play(it)) }
            assertNull(state.interaction)
            leaveFor(OVERNIGHT)
        }
        MiniPhone(kept).close()
        val all = listOf("miss 18 tool", "miss 18 tool", "solved 18 hint 1", "left 18", "stop 18 day")
        assertEquals(all, kept.briefs(" 18"))
    }

    /** One wrong time, the save is copied, another wrong time. Then the copy comes back, and he goes on from there. */
    @Test
    fun anOlderSaveDoesNotGiveTheSameMissTwice() {
        val (first, second) = inputs(TWO_WRONG_TIMES)
        val kept = Kept()

        fun evening(vararg wrong: Input) =
            MiniPhone(kept).run {
                wrong.forEach(::play)
                leaveFor(OVERNIGHT)
                kept.records.filterIsInstance<PanelRecord.Miss>().joinToString(" ") { "${it.nth}" }
            }
        MiniPhone(kept).use { it.playAll(FIRST_CHAT) }
        assertEquals("1", evening(first))
        val copy = MemoryFiles().also { it.takeBack(kept.save) }
        assertEquals("1 2", evening(second))
        kept.save.takeBack(copy)
        assertEquals("1 2", evening(second))
        assertEquals("1 2 3", evening(second))
        assertEquals("1 2 3 4", evening(second))
    }

    @Test
    fun startedAgainAtAnOpenQuestionItGivesNoMissTwice() {
        val kept = Kept()
        MiniPhone(kept).use { phone ->
            phone.playAll(FIRST_CHAT + TWO_WRONG_TIMES)
            phone.act(Intent.Route("title", null, phone.state.playback))
            phone.act(Intent.RestartEpisode)
            phone.follow()
            phone.playAll(FIRST_CHAT + TWO_WRONG_TIMES)
        }
        assertEquals(listOf("miss 18 tool", "miss 18 tool"), kept.briefs("miss"))
    }

    /** The engine says itself that it had to take an older copy. Without that word this would be his third miss. */
    @Test
    fun anOlderCopyThatTheEngineTookGivesNoMissTwice() {
        assertEquals(listOf("miss 18 tool"), afterTwoMisses { it })
        assertEquals(emptyList(), afterTwoMisses { it.copy(notice = SessionNotice.RESTORED_FROM_BACKUP) })
    }

    /** The file knows two misses, the save only the first of them. Then he misses for the second time. */
    private fun afterTwoMisses(change: (SessionState) -> SessionState): List<String> {
        val kept = Kept()
        val new = mutableListOf<PanelRecord>()
        MiniPhone(kept).use { phone ->
            val (first, second) = inputs(TWO_WRONG_TIMES)
            phone.playAll(FIRST_CHAT)
            phone.play(first)
            val miss = kept.records.last() as PanelRecord.Miss
            val known = kept.records + miss.copy(nth = miss.nth.inc())
            val watch = PanelWatch(known, ShownLine(MiniTitle::script), { PanelNow(someDay, MIDNIGHT) }, new::add)
            watch.back(PanelPause(miss.at, someDay, MIDNIGHT, phone.state.committedInputs))
            watch.see(phone.state.copy(status = SessionStatus.BOOTING, committedInputs = NOTHING))
            watch.see(change(phone.state))
            phone.play(second)
            watch.see(change(phone.state))
        }
        return new.map { it.brief() }
    }
}
