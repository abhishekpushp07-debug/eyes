package studio.sim

import org.junit.Rule
import studio.engine.query.CallLog.Way
import studio.engine.query.callLog
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the chat says he has missed, the list of calls says as well, and not more. */
@Suppress("MagicNumber") // Two rings of one evening, counted.
internal class MissedTwiceTest {
    @get:Rule
    val title = WrittenTitle()

    /** Ravi rings twice, and the phone says so in one line. That is not three times. */
    @Test
    fun twoRingsAndTheLineThatCountsThemAreTwoCalls() {
        val rings = "* 21:01 · Incoming voice call · Ravi\n* 21:02 · Incoming voice call · Ravi\n"
        val (calls, _) = log(rings + "* 21:03 · 2 missed voice calls · Ravi")
        assertEquals(
            2,
            calls
                .filter { (who, way) ->
                    who == RAVI && way == Way.Missed
                }.sumOf { (_, _, times) -> times },
        )
    }

    /** He refuses Ravi, he talks with Maya, and two hours later he misses Ravi. The list and the badge know that. */
    @Test
    fun whoeverHeRefusedCanStillBeMissedLater() {
        val (calls, unseen) = log(REFUSED + TALK + "@ Ravi\n* 23:00 · Missed voice call · Ravi · 23:00")
        assertEquals(
            listOf(Way.Declined to 1, Way.Missed to 1),
            calls.filter { it.first == RAVI }.map {
                it.second to
                    it.third
            },
        )
        assertEquals(1, unseen)
    }

    private fun log(rows: String): Pair<List<Triple<String?, Way, Int>>, Int> {
        val night = title.compile(BEGINS + rows + ENDS, CAST, RINGS.takeIf { REFUSED in rows }.orEmpty())
        return StoredPhone(night.title, night.episodes, mapOf(0 to Input.Choose(0, 1))).use { phone ->
            val log = phone.play(phone.open()) { it.status == SessionStatus.EPISODE_ENDED }.last().callLog()
            log.calls.map { Triple(it.contact?.value, it.way, it.times) } to log.unseen
        }
    }

    private companion object {
        const val RAVI = "ravi"
        const val BEGINS = "= EP 1 | Night | 3 Nov 2030 | It rings.\n@ Maya\n21:00 Maya: Awake?\n"
        const val ENDS = "\n@ Maya\n23:05 Maya: Good night.\n! 23:05 · Maya: Good night."
        const val REFUSED =
            "* 21:01 · Incoming voice call · Ravi\n? Ravi is calling\n" +
                "- [ok] Yes. => You pick up. {TAKEN}\n- [ok] Not now. => The screen goes dark. {LEFT}\n"
        const val TALK =
            "21:02 Maya: Who was that?\n* 21:03 · Incoming voice call · Maya\n@ CALL · Maya\n21:03 Maya: Listen.\n" +
                "* Voice call ended · Maya · 0 min 09 sec\n"
        const val CAST = """
            contacts = [
                { id = 'asha', name = 'Asha', kind = 'ME' },
                { id = 'maya', name = 'Maya' },
                { id = 'ravi', name = 'Ravi' },
            ]
        """
        const val RINGS = """
            [[choice]]
            at = "Ravi is calling"

            [[choice.option]]
            at = "Yes."
            call = "answer"

            [[choice.option]]
            at = "Not now."
            call = "decline"
        """
    }
}
