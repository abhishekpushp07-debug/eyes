package studio.sim

import org.junit.Test
import studio.engine.query.CallLog
import studio.engine.query.callLog
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.kernel.PinId
import kotlin.test.assertEquals

/** One ring is one line in the list of calls, and what he did with it stands there. */
internal class RefusedCallLogTest {
    private val data = LocalSimulation.calls

    @Test
    fun whatHeDoesWithTheRingStandsThereOnce() {
        val ways = listOf(CallLog.Way.Answered, CallLog.Way.Declined, CallLog.Way.Declined, CallLog.Way.Missed)
        val found = ways.indices.map(::wayOfTheLastRing)
        assertEquals(ways.map { listOf(it) to if (it == CallLog.Way.Missed) TWICE else ONCE }, found)
    }

    /** What the list says of the one who rang at 01:11, and how many calls it says he missed. */
    private fun wayOfTheLastRing(option: Int): Pair<List<CallLog.Way>, Int> {
        val answers = before + (RING to Input.Choose(RING, option))
        return StoredPhone(data.title, data.episodes, answers).use { phone ->
            val log = phone.play(phone.open()) { it.status == SessionStatus.EPISODE_ENDED }.last().callLog()
            val his = log.calls.filter { it.contact?.value == "wim" && it.at?.clock?.format() == "01:11" }
            his.map { it.way } to log.unseen
        }
    }

    private companion object {
        // Tove rang at 00:57, before he had the phone in his hand. That call he has missed on every road.
        const val ONCE = 1
        const val TWICE = 2
        const val FIRST = 0
        const val REPLY = 1
        const val WHO = 2
        const val WHAT = 3
        const val RING = 4
        val before =
            mapOf(
                FIRST to Input.Choose(FIRST, FIRST),
                REPLY to Input.Choose(REPLY, FIRST),
                WHO to Input.Present(WHO, PinId("P01")),
                WHAT to Input.Present(WHAT, PinId("P02")),
            )
    }
}
