package studio.sim

import org.junit.Rule
import org.junit.Test
import studio.engine.query.CallLog.Way
import studio.engine.query.callLog
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.call
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The phone dies while it rings and the story asks him about it. It rings on for what was left, and is missed once. */
@Suppress("MagicNumber") // The first tick, and one call.
internal class DyingRingTest {
    @get:Rule
    val title = WrittenTitle()

    @Test
    fun aRingThatDiedInTheMiddleRingsOutInTheTimeItHadLeft() {
        val night = title.compile(NIGHT, CAST, RINGS)
        for (ticks in listOf(1, HALF, ALL)) {
            StoredPhone(night.title, night.episodes).use { phone ->
                val first = phone.open()
                var rang = 0
                phone.play(first) { it.asksAboutHer() && ++rang == ticks }
                phone.stop(first)
                val again = phone.open()
                assertTrue(again.state.value.asksAboutHer(), "It rings, and it is the same call")
                val left = checkNotNull(again.state.value.director.deadline).remainingMs
                assertEquals((ALL_MS - left).inTicks(), ticks, "After $ticks tenths of a second")
                val rest = phone.play(again) { it.status == SessionStatus.EPISODE_ENDED }
                assertEquals(left.inTicks(), rest.count { it.asksAboutHer() })
                val log = rest.last().callLog()
                val calls = log.calls.map { it.contact?.value to it.way }
                assertEquals(listOf(HER to Way.Missed, HIM to Way.Answered), calls)
                assertEquals(1, log.unseen)
            }
        }
    }

    private fun Long.inTicks() = ((this + TICK_MS - 1) / TICK_MS).toInt()

    private fun SessionState.asksAboutHer() =
        (call as? CallState.Ringing)?.from?.value == HER && director.deadline != null

    private companion object {
        const val TICK_MS = 100L
        const val ALL_MS = 18_000L
        const val ALL = 179
        const val HALF = 90
        const val HER = "kavita"
        const val HIM = "ravi"
        const val NIGHT = """
            = EP 1 | रात | 3 Nov 2030 | फ़ोन बजता है।
            @ कविता
            21:00 कविता: जाग रहे हो?
            * 21:01 · Incoming voice call · कविता
            ? वह बुला रही है
            - [ok] हाँ। => You pick up. {TAKEN}
            - [ok] बजने दो। => The screen goes dark. {LEFT}
            % IF TAKEN | At once
            @ CALL · कविता
            21:01 कविता: पहली बार में ही?
            * Voice call ended · कविता · 0 min 07 sec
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
            ring = 6

            [[choice.option]]
            at = "हाँ।"
            call = "answer"

            [[choice.option]]
            at = "बजने दो।"
            call = "ringout"
        """
    }
}
