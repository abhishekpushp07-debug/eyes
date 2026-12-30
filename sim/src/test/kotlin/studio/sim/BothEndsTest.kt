package studio.sim

import org.junit.Rule
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.phone.Phones
import studio.engine.query.CallLog
import studio.engine.query.callLog
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.call
import studio.engine.session.callLine
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One night on two phones. The call between them is heard from both ends. */
internal class BothEndsTest {
    @get:Rule
    val title = WrittenTitle()
    private val frames by lazy { play(NIGHT) }

    @Test
    fun theSameCallIsAnsweredOnOnePhoneAndPlacedOnTheOther() {
        val rings = CallState.Ringing(ravi)
        val dials = CallState.Dialing(asha)
        assertEquals(listOf(rings, dials), frames.map { it.call }.filter { it.isWaiting() }.distinctRuns())
        val lengths = frames.map { it.call }.filterIsInstance<CallState.Ended>().distinct()
        val told = listOf(ravi to TOGETHER, asha to TOGETHER)
        assertEquals(told, lengths.map { it.with to it.durationSec })
    }

    @Test
    fun theOwnerOfAPhoneSpeaksForThePlayerAndTheOtherEndForItself() {
        val spoken =
            frames
                .mapNotNull { frame -> frame.connected()?.let { Triple(frame.hand(), it.with, it.speaking) } }
                .filter { it.third != null }
                .distinctRuns()
        val first = listOf(ravi, me, ravi).map { Triple("asha", ravi, it) }
        val second = listOf(me, asha, me).map { Triple("ravi", asha, it) }
        assertEquals(first + second, spoken)
    }

    @Test
    fun aCallIsTakenOnTheLineOfThePhoneInTheHand() {
        val lines = frames.filter { it.call != CallState.Idle && it.call !is CallState.Ended }.map { it.callLine }
        val expected = listOf("asha-call-ravi", "ravi-call-asha")
        assertEquals(expected.map { OpContext.InThread(ThreadId(it)) }, lines.distinctRuns())
    }

    @Test
    fun everyPhoneHasALogOfItsOwn() {
        val logs = frames.associate { it.hand() to it.callLog().calls }
        assertEquals(listOf(Row(ravi, CallLog.Way.Answered, TOGETHER)), logs.rows("asha"))
        assertEquals(listOf(Row(asha, CallLog.Way.Placed, TOGETHER)), logs.rows("ravi"))
    }

    private data class Row(
        val with: ContactId?,
        val way: CallLog.Way,
        val seconds: Int?,
    )

    private fun Map<String, List<CallLog.Entry>>.rows(phone: String): List<Row> =
        getValue(phone).map { Row(it.contact, it.way, it.seconds) }

    private fun SessionState.hand(): String = assertNotNull(Phones.inHand(this)).phone.value

    private fun SessionState.connected() = call as? CallState.Connected

    private fun CallState.isWaiting() = this is CallState.Ringing || this is CallState.Dialing

    private fun <T> List<T>.distinctRuns(): List<T> = filterIndexed { index, it -> getOrNull(index.dec()) != it }

    private fun play(script: String): List<SessionState> =
        buildList { runLiveSession(title.compile(script, CAST), SEED, Pace.NORMAL, watch = ::add) }

    private companion object {
        const val SEED = 1L
        const val TOGETHER = 40
        val me = ContactId("me")
        val asha = ContactId("asha")
        val ravi = ContactId("ravi")

        const val NIGHT = """
            = EP 1 | Twice | 3 Nov 2030 | One call, heard at both ends.
            # PHONE: Asha, from 21:00
            @ Ravi
            21:00 Ravi: Are you awake?
            * 21:01 · Incoming voice call · Ravi
            @ CALL · Ravi
            21:01 Ravi: I found it.
            21:01 Asha: Where was it?
            21:02 Ravi: In my own coat.
            * Voice call ended · Ravi · 0 min 40 sec
            # PHONE: Ravi, from 21:00, the same evening again
            @ Asha
            21:00 ME: Are you awake?
            * 21:01 · Calling · Asha · ringing
            @ CALL · Asha
            21:01 ME: I found it.
            21:01 Asha: Where was it?
            21:02 Ravi: In my own coat.
            * Voice call ended · Asha · 0 min 40 sec
            @ Asha
            21:03 Asha: Third floor.
            ! 21:04 · Asha: Third floor.
        """
        const val CAST = """
            contacts = [
                { id = 'me', name = 'ME', kind = 'ME' },
                { id = 'asha', name = 'Asha' },
                { id = 'ravi', name = 'Ravi' },
            ]
        """
    }
}
