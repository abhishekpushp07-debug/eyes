package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import org.junit.Test
import studio.engine.director.Recap
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a stranger found that nothing would have noticed, when he broke the waits of a scene behind a page (decision 142). */
internal class SceneBehindPageTest {
    private val inScene = listOf(Op.Enter(OpContext.InScene))
    private val beats = listOf("Rain.", "Somebody waits under the lamp.").map { Op.Narrate(listOf(it)) }
    private val mine = Op.Say(ClockStory.me, Body.Text("Look out of the window."))
    private val chat = Op.Enter(ClockStory.chat)
    private val after = List(LINES) { ClockStory.line("Did you see him?") }
    private val story = ClockStory.pack(listOf(chat, mine) + inScene + beats + chat + after + ClockStory.ask)

    private fun ClockedSession.until(there: () -> Boolean) {
        repeat(A_MINUTE) { if (!there()) advance(TICK) }
        check(there()) { "Never came: $screen" }
    }

    private fun ClockedSession.begin() {
        director.setAutoSend(true)
        now(Intent.Unlock(), Intent.Focus(ClockStory.chat))
    }

    /** He would come back to a scene that has already begun, and the chat he left would be gone. */
    @Test
    fun theSceneDoesNotOpenBehindThePage() =
        ClockStory.session(story).use { v ->
            v.begin()
            v.until { v.screen.revealed == MINE }
            v.now(Intent.Covered(true))
            v.advance(TEN_MINUTES)
            assertNull(v.screen.scene)
            v.now(Intent.Covered(false))
            v.until { v.screen.scene != null }
        }

    /** Its lines stay. They need his eyes as little as the ones before the scene. */
    @Test
    fun theChatAfterTheSceneGoesOnBehindThePage() =
        ClockStory.session(story).use { v ->
            v.begin()
            v.until { v.screen.revealed == SECOND_BEAT && v.director.state.value.status == SessionStatus.WAITING_FOCUS }
            v.now(Intent.Focus(ClockStory.chat))
            v.until { v.screen.revealed == FIRST_AFTER }
            assertNull(v.screen.scene)
            v.now(Intent.Covered(true))
            v.advance(TEN_MINUTES)
            assertEquals(ALL, v.screen.revealed)
        }

    /** A phone that lies open under a page for an hour is not woken for a beat that may not begin. */
    @Test
    fun nothingWakesThePhoneWhileTheSceneWaits() {
        var waits = NONE
        val phone: ClockedSession =
            VirtualDirector(
                { scope, clock ->
                    val sleeper: suspend (Long) -> Unit = { ms ->
                        waits++
                        delay(ms)
                    }
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, ClockStory.title, story, clock, sleeper, dispatcher = dispatcher)
                },
                { it.state },
            )
        phone.use { v ->
            v.advance(AT_ONCE)
            v.begin()
            v.until { v.screen.revealed == FIRST_BEAT }
            v.now(Intent.Covered(true))
            v.advance(TEN_MINUTES)
            val quiet = waits
            v.advance(TEN_MINUTES)
            assertEquals(quiet, waits)
        }
    }

    /** Under the page about last evening something else still runs, a tick on his message. It costs the beat nothing. */
    @Test
    fun whatRanUnderTheRecapIsNotTakenFromTheBeat() {
        val rest = left(AT_ONCE)
        for (stay in FIRST_STAY..STAYS) assertEquals(rest, left(stay * STRIDE), "after ${stay * STRIDE} under the page")
    }

    /** So long the first beat still stands after he has closed the page that lay there for [stay]. */
    private fun left(stay: Long): Long =
        ClockStory.session(story).use { v ->
            v.begin()
            v.until { v.screen.revealed == FIRST_BEAT }
            v.now(Intent.Pause)
            v.advance(Recap.RETURN_AFTER_MS + TICK)
            v.now(Intent.Resume)
            v.advance(stay)
            v.now(Intent.DismissRecap(v.director.state.value.playback))
            val back = v.nowMs
            v.until { v.screen.revealed == SECOND_BEAT }
            v.nowMs - back
        }

    private companion object {
        const val MINE = 1
        const val FIRST_BEAT = 2
        const val SECOND_BEAT = 3
        const val FIRST_AFTER = 4
        const val LINES = 3
        const val ALL = 6
        const val NONE = 0
        const val FIRST_STAY = 1
        const val AT_ONCE = 0L
        const val TICK = 1L
        const val STRIDE = 97L
        const val STAYS = 40
        const val A_MINUTE = 60_000
        const val TEN_MINUTES = 600_000L
    }
}
