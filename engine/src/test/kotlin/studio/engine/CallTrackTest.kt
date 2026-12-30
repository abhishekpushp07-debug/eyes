package studio.engine

import studio.engine.CallStory.Companion.asha
import studio.engine.CallStory.Companion.atHome
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.inChat
import studio.engine.CallStory.Companion.inOldChat
import studio.engine.CallStory.Companion.maa
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.option
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.session.CallState
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.ir.Op
import studio.script.model.story.CallScript
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CallTrackTest {
    private val ringing = CallState.Ringing(ravi.id)

    /** Nothing in the script lets him take it, so the screen offers no button for it. */
    private val unanswered = ringing.copy(answers = false)
    private val hungUp = CallState.Ended(ravi.id, LENGTH_SEC, null)

    @Test
    fun anAnsweredCallRingsSpeaksAndEndsOnItsWrittenLength() {
        val story =
            CallStory(
                listOf(
                    inChat,
                    maa.says("Before"),
                    event("incoming"),
                    onTheLine,
                    ravi.says("One two three"),
                    asha.says("One"),
                    ravi.says("One two three four five"),
                    event("ended", ravi, "dur" to CallStory.LENGTH, "note" to "she hung up"),
                    atHome,
                    maa.says("After"),
                ),
            )
        val expected =
            listOf(
                CallState.Idle,
                ringing,
                CallState.Connected(ravi.id, NONE, ravi.id, AFTER_THREE_WORDS, THREE * WORD_MS),
                CallState.Connected(ravi.id, AFTER_THREE_WORDS, asha.id, AFTER_FOUR_WORDS, WORD_MS),
                CallState.Connected(ravi.id, AFTER_FOUR_WORDS, ravi.id, LENGTH_MS, FIVE * WORD_MS),
                hungUp.copy(note = "she hung up"),
                CallState.Idle,
            )
        assertEquals(expected, story.states())
    }

    @Test
    fun aDialledCallWaitsAndConnectsWithTheFirstWord() {
        val call = listOf(event("dialing"), onTheLine, ravi.says("Yes"), ended())
        val states = CallStory(listOf(inChat) + call + atHome + maa.says("After")).states()
        val spoken = CallState.Connected(ravi.id, NONE, ravi.id, LENGTH_MS, WORD_MS)
        assertEquals(listOf(CallState.Idle, CallState.Dialing(ravi.id), spoken, hungUp, CallState.Idle), states)
        val dialledOnTheLine = listOf(inChat, maa.says("Before"), onTheLine) + call
        assertEquals(listOf(CallState.Dialing(ravi.id), spoken, hungUp), CallStory(dialledOnTheLine).states().drop(ONE))
    }

    @Test
    fun aMissedCallNeverRingsAndAnUnansweredRingStops() {
        val missed = CallStory(listOf(inChat, event("missed"), maa.says("After")))
        assertEquals(listOf<CallState>(CallState.Idle), missed.states())
        val rang = CallStory(listOf(inChat, event("incoming"), event("missed"), maa.says("After")))
        assertEquals(listOf(CallState.Idle, unanswered, CallState.Idle), rang.states())
        val written = CallStory(listOf(inChat, event("incoming"), maa.says("Why don't you answer?")))
        assertEquals(listOf(CallState.Idle, unanswered, CallState.Idle), written.states())
    }

    @Test
    fun aCallWithoutAnEndStaysOpenWhileOthersWrite() {
        val open = listOf(event("incoming"), onTheLine, ravi.says("Hello"), atHome, maa.says("Dinner?"))
        val onTheLineStill = CallState.Connected(ravi.id, NONE, ravi.id, overMs = WORD_MS)
        assertEquals(listOf(CallState.Idle, unanswered, onTheLineStill), CallStory(open).states())
        val others = open + event("incoming", maa) + event("missed", maa) + ended(maa)
        assertEquals(onTheLineStill, CallStory(others).states().last())
    }

    @Test
    fun aRingWithNothingButALengthIsStillACall() {
        val states = CallStory(listOf(inChat, event("incoming"), ended(), maa.says("After"))).states()
        assertEquals(listOf(CallState.Idle, ringing, hungUp, CallState.Idle), states)
    }

    @Test
    fun aDialWithNothingButALengthIsACallOnlyWhereCallsAreWritten() {
        val dialled = listOf(inChat, event("dialing"), ended(), maa.says("After"))
        assertEquals(listOf<CallState>(CallState.Idle), CallStory(dialled).states())
        val later = listOf(event("incoming"), onTheLine, ravi.says("Yes"), ended())
        val states = CallStory(dialled + later).states()
        assertEquals(
            listOf(CallState.Idle, CallState.Dialing(ravi.id), hungUp, CallState.Idle, ringing),
            states.take(FIVE),
        )
    }

    @Test
    fun anEndWithoutItsCallChangesNothing() {
        val lines = listOf(inChat, ended(), event("incoming"), event("missed"), ended(), event("incoming"), ended(maa))
        val states = CallStory(lines + maa.says("After")).states()
        assertEquals(listOf(CallState.Idle, unanswered, CallState.Idle, unanswered, CallState.Idle), states)
    }

    /** Somewhere else a call is over. His phone rings on, and it is Ravi whom he can still take. */
    @Test
    fun somebodyElsesEndDoesNotCutOffARing() {
        val lines = listOf(inChat, event("incoming"), ended(maa), ended(), maa.says("After"))
        val calls = CallStory(lines).play().associate { it.revealed to it.call }
        assertEquals(listOf(unanswered, unanswered, hungUp), listOf(ONE, TWO, THREE).map(calls::getValue))
    }

    @Test
    fun aCallInAnOldChatDoesNotRing() {
        val old = listOf(inOldChat, event("incoming"), ended())
        assertEquals(listOf<CallState>(CallState.Idle), CallStory(old + inChat + maa.says("After")).states())
        val words = listOf(event("incoming"), onTheLine, ravi.says("Look at it"))
        val during = CallStory(listOf(inChat) + words + old + onTheLine + ravi.says("Seen?") + ended())
        val spoken = during.states().filterIsInstance<CallState.Connected>()
        assertTrue(spoken.first().reachesMs < LENGTH_MS)
        assertEquals(LENGTH_MS, spoken.last().reachesMs)
        assertEquals(listOf(CallState.Idle, ringing) + spoken + hungUp, during.states())
    }

    @Test
    fun aChoiceOnARingingPhoneNeitherAnswersNorHangsUp() {
        for (spoken in listOf(false, true)) {
            val options = listOf(option("Let it ring", "WAIT", spoken), option("Take it", "TAKE", spoken))
            val ops = listOf(inChat, event("incoming"), onTheLine, Op.Ask(NOTHING), ravi.says("Yes"), ended())
            val moments = CallStory(ops, options).play()
            assertEquals(listOf(ringing, ringing), moments.map { it.call }.subList(ONE, THREE))
            assertTrue(moments[THREE].call is CallState.Connected)
        }
    }

    @Test
    fun theClockLandsOnTheWrittenLengthOnEveryRoad() {
        for (road in listOf(NOTHING, ONE)) {
            val moments = talk.play(road)
            val lines = moments.map { it.call }.filterIsInstance<CallState.Connected>()
            assertEquals(NONE, lines.first().elapsedMs)
            for ((line, next) in lines.zipWithNext()) assertEquals(line.reachesMs, next.elapsedMs)
            assertTrue(lines.all { it.elapsedMs < it.reachesMs }, lines.toString())
            assertEquals(LENGTH_MS, lines.last().reachesMs)
            assertTrue(hungUp in moments.map { it.call })
        }
    }

    @Test
    fun theEndThatThePlayerSawHasTheLastWordAboutTheLength() {
        val short = event("ended", ravi, "dur" to "0 min 7 sec")
        val before = listOf(inChat, event("incoming"), onTheLine, ravi.says("Go or stay?"), Op.Ask(NOTHING))
        val roads =
            listOf(
                Op.JumpUnless(flag("GO"), before.size + THREE),
                ravi.says("Then go"),
                short,
                Op.JumpUnless(flag("STAY"), before.size + SIX),
                ravi.says("Good that you stay with me"),
                ended(),
            )
        val options = listOf(option("Go", "GO"), option("Stay", "STAY"))
        val story = CallStory(before + roads + atHome + maa.says("After"), options)
        for ((road, seconds) in listOf(SHORT_SEC, LENGTH_SEC).withIndex()) {
            val states = story.play(road).map { it.call }
            val reached = states.filterIsInstance<CallState.Connected>().last().reachesMs
            assertEquals(CallState.Ended(ravi.id, seconds, null), states.first { it is CallState.Ended })
            assertEquals(seconds * SECOND_MS, reached)
        }
    }

    @Test
    fun theScreenKnowsTheWordsOfTheCallItShows() {
        val twice = listOf(event("missed"), event("incoming"), onTheLine, ravi.says("Yes"), ended())
        val story = CallStory(listOf(inChat, event("incoming")) + twice + inChat + event("incoming") + ended())
        val (first) = CallScript.of(story.title.cast, story.pack)
        val words = story.play().map { it.script }
        assertEquals(listOf(null, null, null, first, first, first, null, null), words)
        val video = CallStory(listOf(inChat, event("incoming", ravi, "kind" to "video"), ended()))
        assertEquals(CallState.Ringing(ravi.id, video = true), video.states()[ONE])
    }

    @Test
    fun aRestoreAtEveryStepShowsTheSameCall() {
        for (road in listOf(NOTHING, ONE)) {
            val moments = talk.play(road)
            assertEquals(List(moments.size) { it }, moments.map { it.revealed })
            for (moment in moments) {
                val again = talk.restored(moment)
                assertEquals(
                    moment.call to moment.script,
                    again.call to again.callScript,
                    "After item ${moment.revealed}",
                )
            }
        }
    }

    /** The road on which nobody answers is written first. The ring still leads to the words behind it. */
    @Test
    fun aRingFindsItsCallBehindTheRoadWhereNobodyAnswers() {
        val before = listOf(inChat, event("incoming"), Op.Ask(NOTHING))
        val nobody = listOf(Op.JumpUnless(flag("WAIT"), before.size + THREE), event("missed"), maa.says("Who was it?"))
        val answered = listOf(onTheLine, ravi.says("Yes"), ended())
        val road = Op.JumpUnless(flag("TAKE"), before.size + nobody.size + answered.size.inc())
        val options = listOf(option("Let it ring", "WAIT"), option("Take it", "TAKE"))
        val story = CallStory(before + nobody + road + answered + atHome + maa.says("After"), options)
        val call = CallScript.of(story.title.cast, story.pack).single()
        val waited = story.play(NOTHING)
        assertEquals(listOf(CallState.Idle, ringing, ringing, CallState.Idle), waited.map { it.call }.take(FOUR))
        val taken = story.play(ONE)
        assertEquals(listOf(null, call, call, call, call, null), taken.map { it.script })
        for (moment in waited + taken) assertEquals(moment.script, story.restored(moment).callScript)
    }

    private fun CallStory.states(): List<CallState> =
        play().map { it.call }.fold(emptyList()) { all, next -> if (all.lastOrNull() == next) all else all + next }

    /** A question on the line, two alternatives of a different length, and one end for both. */
    private val talk: CallStory by lazy {
        val before = listOf(inChat, event("incoming"), onTheLine, ravi.says("Where are you?"), Op.Ask(NOTHING))
        val short = listOf(ravi.says("Then stay there"))
        val long = listOf(asha.says("I am at the gate"), ravi.says("I see you"), ravi.says("Wait for me"))
        val firstEnd = before.size + ONE + short.size
        val alternatives =
            listOf(Op.JumpUnless(flag("HOME"), firstEnd)) + short +
                Op.JumpUnless(flag("OUT"), firstEnd + ONE + long.size) + long
        val options = listOf(option("At home", "HOME", spoken = true), option("Outside", "OUT", spoken = true))
        CallStory(before + alternatives + ended() + atHome + maa.says("After"), options)
    }

    private fun flag(name: String) = FlagExpr(listOf(FlagExpr.Term(FlagId(name), negated = false)))

    private companion object {
        const val NOTHING = 0
        const val NONE = 0L
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val LENGTH_SEC = 52
        const val LENGTH_MS = 52_000L

        const val SHORT_SEC = 7
        const val SECOND_MS = 1_000L
        const val FOUR = 4
        const val FIVE = 5
        const val SIX = 6
        const val WORD_MS = 400L

        // Three, one and five words of nine.
        const val AFTER_THREE_WORDS = 17_333L
        const val AFTER_FOUR_WORDS = 23_111L
    }
}
