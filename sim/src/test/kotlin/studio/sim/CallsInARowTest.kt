package studio.sim

import org.junit.Rule
import org.junit.Test
import studio.engine.director.TimePolicy
import studio.engine.query.CallLog.Way
import studio.engine.query.callLog
import studio.engine.query.callWords
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.call
import studio.engine.vm.Input
import studio.engine.world.Item
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** She rings, he lets it go, she rings again, and then somebody else does. The phone may die in every moment of it. */
internal class CallsInARowTest {
    @get:Rule
    val title = WrittenTitle()
    private val data by lazy { title.compile(NIGHT, CAST, RINGS) }

    @Test
    fun wheneverThePhoneDiesTheSameCallsGoOn() {
        for ((ring, first) in listOf(FIRST to (Way.Answered to FIRST_CALL), SECOND to (Way.Declined to null))) {
            for ((bye, seconds) in listOf(FIRST to LONG, SECOND to SHORT)) {
                val answers =
                    listOf(RING to ring, ON_THE_LINE to bye).associate { (at, it) ->
                        at to
                            Input.Choose(at, it)
                    }
                val whole = play(answers)
                val log = listOf(HER to first, HER to (Way.Answered to seconds), HIM to (Way.Answered to SHORTEST))
                assertEquals<Any>(log, whole.last().log())
                for (policy in TimePolicy.entries) assertEquals(whole.last().log(), play(answers, policy).last().log())
                val moments = whole.distinctBy { it.at() }
                for (moment in moments.dropLast(SECOND)) survives(moment, answers, whole.last())
            }
        }
    }

    /** She has not said a word yet. What she said the last time went with that call. */
    @Test
    fun aNewCallBeginsWithoutTheWordsOfTheLastOne() {
        val frames = play(listOf(RING, ON_THE_LINE).associateWith { Input.Choose(it, FIRST) })
        val taken =
            frames.zipWithNext().filter { (before, now) ->
                before.call is CallState.Ringing && now.call is CallState.Connected
            }
        assertEquals(List(THREE) { emptyList<Item>() }, taken.map { (_, now) -> now.callWords().toList() })
    }

    /** Nobody rings the second time: she is on the line at once. Not a word of the first call may stand there. */
    @Test
    fun aCallWithoutARingBeginsWithoutTheWordsOfTheLastOneToo() {
        val night = title.compile(NIGHT.replace("            * 21:02 · Incoming voice call · कविता\n", ""), CAST, RINGS)
        val frames = play(listOf(RING, ON_THE_LINE).associateWith { Input.Choose(it, FIRST) }, night = night)
        val second =
            frames.dropWhile { it.call !is CallState.Ended }.filter {
                it.call is CallState.Connected &&
                    it.who() == HER
            }
        assertTrue(second.isNotEmpty())
        for (frame in second) assertFalse(FIRST_WORDS in frame.callWords().toString(), "${frame.at()}")
    }

    /** He is on the line with her, and somebody else calls in vain. What she has said stays where it is. */
    @Test
    fun aMissedCallOfSomebodyElseTakesNoWordsAway() {
        val frames = afterTheKnock()
        val knocked = frames.minOf { it.view.revealed }
        for (frame in frames.filter { it.view.revealed == knocked }) {
            assertTrue(HER_WORDS in frame.callWords().toString(), "${frame.at()}")
        }
    }

    /** And when she goes on it is still the same call: one row in the list, and every word of it to read again. */
    @Test
    fun whatSheSaysAfterItBelongsToTheSameCall() {
        for (frame in afterTheKnock()) {
            assertTrue(
                HER_WORDS in frame.callWords().toString(),
                "${frame.at()} ${frame.callLog().calls.map { it.rows }}",
            )
        }
    }

    /** She is on the line for the second time, and he has just missed the other one. */
    private fun afterTheKnock(): List<SessionState> {
        val knock = "            @ रवि\n            * Missed voice call · रवि · 21.02\n            @ CALL · कविता\n"
        val night = title.compile(NIGHT.replace(BEGINS, BEGINS + knock), CAST, RINGS)
        return play(listOf(RING, ON_THE_LINE).associateWith { Input.Choose(it, FIRST) }, night = night).filter {
            it.call is CallState.Connected && it.who() == HER &&
                it.callLog().calls.any { call -> call.contact?.value == HIM }
        }
    }

    /** The second time he calls her. The phone dies while it rings at her end, and he is not asked about the first ring again. */
    @Test
    fun whoeverCallsBackIsStillCallingWhenThePhoneHasDied() {
        val placed = NIGHT.replace("* 21:02 · Incoming voice call · कविता", "* Calling · कविता · ringing")
        val night = title.compile(placed, CAST, RINGS)
        val answers = mapOf(RING to Input.Choose(RING, SECOND), ON_THE_LINE to Input.Choose(ON_THE_LINE, FIRST))
        val whole = play(answers, night = night)
        val moments = whole.filter { it.call is CallState.Dialing }.distinctBy { it.at() }
        assertTrue(moments.isNotEmpty())
        for (moment in moments) survives(moment, answers, whole.last(), night)
    }

    private fun survives(
        moment: SessionState,
        answers: Map<Int, Input>,
        end: SessionState,
        night: CompiledInputs = data,
    ) = StoredPhone(night.title, night.episodes, answers).use { phone ->
        val first = phone.open()
        val before = phone.play(first) { it.at() == moment.at() }.last()
        phone.stop(first)
        val again = phone.open()
        val after = again.state.value
        val told = "${before.at()}"
        // Before the first word nobody has heard that he picked up, and it rings again. A line just closed closes again.
        if (before.call is CallState.Ringing || before.call is CallState.Dialing || before.callWords().isNotEmpty()) {
            assertEquals(before.who(), after.who(), told)
            assertEquals(before.callWords(), after.callWords(), told)
        }
        assertEquals(before.director.deadline?.remainingMs, after.director.deadline?.remainingMs, told)
        assertEquals(end.log(), phone.play(again) { it.status == SessionStatus.EPISODE_ENDED }.last().log(), told)
    }

    private fun play(
        answers: Map<Int, Input>,
        policy: TimePolicy = TimePolicy.Standard,
        night: CompiledInputs = data,
    ): List<SessionState> =
        StoredPhone(night.title, night.episodes, answers).use { phone ->
            val session = phone.open()
            session.setTimePolicy(policy)
            phone.play(session) { it.status == SessionStatus.EPISODE_ENDED }
        }

    private fun SessionState.at() = Triple(view.revealed, call::class.simpleName, director.mode)

    private fun SessionState.who(): String? =
        when (val now = call) {
            is CallState.Ringing -> now.from.value
            is CallState.Connected -> now.with.value
            is CallState.Dialing -> now.with.value
            else -> null
        }

    private fun SessionState.log() = callLog().calls.map { it.contact?.value to (it.way to it.seconds) }

    private companion object {
        const val RING = 0
        const val ON_THE_LINE = 1
        const val FIRST = 0
        const val SECOND = 1
        const val THREE = 3
        const val FIRST_CALL = 7
        const val SHORT = 5
        const val LONG = 40
        const val SHORTEST = 9
        const val HER = "kavita"
        const val HER_WORDS = "अब बताओ।"
        const val BEGINS = "            21:02 कविता: अब बताओ।\n"
        const val FIRST_WORDS = "पहली बार में ही?"
        const val HIM = "ravi"
        const val NIGHT = """
            = EP 1 | रात | 3 Nov 2030 | फ़ोन बजता है।
            @ कविता
            21:00 कविता: जाग रहे हो?
            * 21:01 · Incoming voice call · कविता
            ? वह बुला रही है
            - [ok] हाँ। => You pick up. {TAKEN}
            - [ok] अभी नहीं। => The screen goes dark. {LEFT}
            % IF TAKEN | At once
            @ CALL · कविता
            21:01 कविता: पहली बार में ही?
            * Voice call ended · कविता · 0 min 07 sec
            % END
            * 21:02 · Incoming voice call · कविता
            @ CALL · कविता
            21:02 कविता: अब बताओ।
            ? Reply
            - [ok] रुको। => कविता: "कितनी देर?"
            - [ok] फिर मिलेंगे। => * Voice call ended · कविता · 0 min 05 sec {BYE}
            % IF -BYE | He stays
            21:03 कविता: ठीक है।
            * Voice call ended · कविता · 0 min 40 sec
            % END
            @ रवि
            * 21:03 · Incoming voice call · रवि
            @ CALL · रवि
            21:03 रवि: कविता कहती है तुम जाग रहे हो।
            * Voice call ended · रवि · 0 min 09 sec
            @ कविता
            21:05 कविता: शुभ रात्रि।
            ! 21:05 · कविता: शुभ रात्रि।
        """
        const val CAST = """
            contacts = [
                { id = 'asha', name = 'आशा', aliases = ['ME'], kind = 'ME' },
                { id = 'kavita', name = 'कविता' },
                { id = 'ravi', name = 'रवि' },
            ]
        """
        const val RINGS = """
            [[choice]]
            at = "वह बुला रही है"

            [[choice.option]]
            at = "हाँ।"
            call = "answer"

            [[choice.option]]
            at = "अभी नहीं।"
            call = "decline"

            [[choice]]
            at = "Reply"
            deadline = 8

            [[choice.option]]
            at = "फिर मिलेंगे।"
            onTimeout = true
        """
    }
}
