package studio.sim

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.query.Timelines
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.Rng
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OpContext
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineRow
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The practice night in the hands of a player: he keeps what the evening gives him and lays his line from that alone. */
internal class P67LineTest {
    private val night by lazy {
        checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p67")).getOrNull())
    }
    private val pack get() = night.episodes.single()

    @Test
    fun theNineteenMinutesLieOnTheLineOfWhatHeKeeps() =
        atTheQuestion {
            assertEquals("", silences(GATE))
            keepPapers()
            assertEquals("20:24-20:31 20:31-20:43", silences())
            assertEquals("20:24-20:43", silences(GATE))
            assertEquals(listOf(emptyList(), listOf("20:24-20:24")), listOf(clashes(), clashes(GATE)))
            // Whatever else he takes with him, nobody speaks for Tarun in these minutes.
            keepMessages()
            assertEquals("20:24-20:43 20:47-21:09", silences(GATE).substringAfter("20:20-20:24 "))
            assertEquals(listOf("20:24-20:24"), clashes(GATE))
        }

    private inner class Player(
        private val time: VirtualDirector<TitleSession, SessionState>,
    ) {
        private val session = time.director
        private val board get() = checkNotNull(Timelines.of(pack)).board(session, session.state.value)

        fun silences(vararg clocks: String) =
            board.gaps(clocks.toSet()).filter { it.lane == TARUN }.joinToString(" ") { it.span() }

        fun clashes(vararg clocks: String) = board.clashes(clocks.toSet()).map { it.span() }

        fun keepPapers() {
            focus(OpContext.InApp(AppId("files")))
            val rows = persistentListOf("loans", "gate").map { LogRowTarget(AssetId(it), FOURTH) }
            for (row in rows) {
                val job = time.scope.launch { assertTrue(session.setRowPin(session.state.value, row, true)) }
                time.advance(NOW)
                assertTrue(job.isCompleted && !job.isCancelled)
            }
        }

        fun keepMessages() {
            val view = session.state.value.view
            for (chat in night.title.cast.threads) {
                val said = view.items(OpContext.InThread(chat.id)).filterIsInstance<Item.Bubble>()
                for (row in said) session.intent(Intent.Play(Input.SavePin(chat.id, row.seq)))
            }
            time.advance(NOW)
        }

        fun focus(place: OpContext) {
            session.intent(Intent.Focus(place))
            time.advance(NOW)
        }
    }

    private fun atTheQuestion(test: Player.() -> Unit) {
        val index = pack.interactions.indexOfFirst { it.prompt.startsWith("For how long") }
        val time =
            VirtualDirector<TitleSession, SessionState>(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, night.title, pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            var asked = false
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            val robot =
                LiveSession(time.director, night.title, pack, time::advance) { input ->
                    if ((input as? Input.Choose)?.interaction == index) {
                        asked = true
                        val here = checkNotNull(time.director.state.value.director.focus)
                        Player(time).apply { test() }.focus(here)
                    }
                }
            assertEquals(Stop.ENDED, robot.run(FirstRight(), Rng(FIRST)).stop)
            assertTrue(asked)
        }
    }

    private fun TimelineRow.span() = "${at.clock}-${until.clock}"

    private companion object {
        const val GATE = "gate"
        const val FOURTH = 4
        const val FIRST = 1L
        const val NOW = 0L
        val TARUN = LaneId("tarun")
    }
}
