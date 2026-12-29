package studio.sim

import org.junit.Rule
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.call
import studio.kernel.ContactId
import kotlin.test.assertEquals

/** The writer's line, compiled and played: whoever says good-bye in an answer has the phone in his hand again. */
internal class HangUpAnswerTest {
    @get:Rule
    val title = WrittenTitle()

    @Test
    fun anAnswerThatHangsUpEndsTheCallOnThePhone() {
        val data = title.compile(NIGHT, CAST)
        val lengths = mutableSetOf<Int?>()
        repeat(RUNS) { seed ->
            val frames = buildList<SessionState> { runLiveSession(data, seed.toLong(), Pace.NORMAL, watch = ::add) }
            val end =
                frames
                    .map { it.call }
                    .filterIsInstance<CallState.Ended>()
                    .distinct()
                    .single()
            assertEquals(ContactId("ravi"), end.with)
            lengths += end.durationSec
            assertEquals(CallState.Idle, frames.last().call)
        }
        assertEquals(setOf<Int?>(SHORT, LONG), lengths, "One answer hangs up, the other one stays a little longer")
    }

    private companion object {
        const val RUNS = 12
        const val SHORT = 5
        const val LONG = 40
        const val NIGHT = """
            = EP 1 | One | 3 Nov 2030 | The phone rings.
            @ Ravi
            21:00 Ravi: Are you awake?
            * 21:01 · Incoming voice call · Ravi
            @ CALL · Ravi
            21:01 Ravi: Are you coming?
            ? Reply
            - [ok] Bye. => * Voice call ended · Ravi · 0 min 05 sec {BYE}
            - [ok] Soon. => Ravi: "How soon?"
            % IF -BYE | He stays on the line
            21:02 Ravi: I am at the gate.
            * Voice call ended · Ravi · 0 min 40 sec
            % END
            @ Ravi
            21:03 Ravi: Good night.
            ! 21:04 · Ravi: Good night
        """
        const val CAST = """
            contacts = [{ id = 'asha', name = 'Asha', aliases = ['ME'], kind = 'ME' }, { id = 'ravi', name = 'Ravi' }]
            [[threads]]
            id = 'ravi'
            written = 'Ravi'
            title = 'Ravi'
            kind = 'CHAT'
            host = 'chat'
            members = ['asha', 'ravi']
        """
    }
}
