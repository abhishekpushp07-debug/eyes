package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Rule
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An evening on the player's own phone goes on after midnight, and between its messages stand some that have a day only. */
internal class MidnightMessageTest {
    @get:Rule
    val title = WrittenTitle()

    /** What he hears and is shown, without the rows themselves. */
    private data class Evening(
        val cues: List<String>,
        val rung: List<String>,
        val clocks: List<String>,
    )

    /** They are history: they stand in the chat, and the evening rings and tells the time as if nobody had written them. */
    @Test
    fun aDayInPlaceOfAMinuteIsHistoryAndRingsNowhere() {
        val (evening, rows) = play(NIGHT)
        val (without, fewer) = play(NIGHT.lines().filterNot { it.trim().matches(DATED) }.joinToString("\n"))
        assertEquals(fewer + OLD, rows)
        assertEquals(without, evening)
        assertTrue(evening.rung.any { "Good night" in it }, "Whatever has a minute rings: ${evening.rung}")
        assertEquals(listOf("1 Jan 2030 23:55", "2 Jan 2030 00:05", "2 Jan 2030 00:07"), evening.clocks)
    }

    private fun play(script: String): Pair<Evening, Int> {
        val data = title.compile(script, CAST)
        val pack = data.episodes.first()
        return VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, data.title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val cues = mutableListOf<String>()
            time.observe(time.director.cues) { cues += "$it" }
            time.director.intent(Intent.SetPace(Pace.NORMAL))
            val robot = LiveSession(time.director, data.title, pack, time::advance)
            assertEquals(Stop.ENDED, robot.run(FirstRight<Input>(), Rng(SEED)).stop)
            val states = time.timeline().map { it.state }
            val rung = states.flatMap { it.director.notices }.map { "${it.context} ${it.preview}" }
            val clocks = states.mapNotNull { it.view.storyClock }.map { "${it.date} ${it.clock.format()}" }
            val rows =
                time.director.state.value.view
                    .items(OpContext.InThread(ThreadId("ash-nana")))
            Evening(cues, rung.distinct(), clocks.distinct()) to rows.size
        }
    }

    private companion object {
        const val SEED = 1L
        const val OLD = 3
        val DATED = Regex("""\d\d \w{3} \d{4} Nana: .+""")
        const val NIGHT = """
            = EP 1 | Late | 1 Jan 2030 | One evening that goes on after midnight.
            # PHONE: Ash, from 23:50
            @ Kit
            23:55 Kit: Are you awake?
            @ Nana
            31 Dec 2029 Nana: The key is under the pot.
            @ Kit
            00:05 Kit: Still awake?
            @ Nana
            01 Jan 2030 Nana: Did you lock the door?
            02 Jan 2030 Nana: It has begun to snow.
            00:07 Nana: Good night.
            ! 00:10 · Kit: Later
        """
        const val CAST = """
            contacts = [
                { id = 'self', name = 'ME', kind = 'ME' },
                { id = 'ash', name = 'Ash' },
                { id = 'kit', name = 'Kit' },
                { id = 'nana', name = 'Nana' },
            ]
        """
    }
}
