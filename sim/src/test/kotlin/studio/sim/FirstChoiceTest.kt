package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Seconds and places of a small, fixed episode.
internal class FirstChoiceTest {
    private val pack = LocalSimulation.mini.episodes.first()

    @Test
    fun theSameWayTakesTheSameTimeAndEveryMillisecondIsNamed() {
        val way = checkNotNull(firstChoice(pack))
        assertEquals(way, firstChoice(pack))
        assertEquals(way.ms, way.waits.sumOf { it.ms })
        assertEquals(way.waits.mapNotNull { it.seq }, (1..way.waits.count { it.seq != null }).toList())
        assertTrue(way.ms in 5_000..45_000, way.report(45_000))
        assertTrue(way.ms > checkNotNull(firstChoice(pack, Pace.FAST)).ms)
    }

    @Test
    fun aLineThatTakesTooLongIsNamedFirst() {
        val long = List(12) { "The rain goes on and nobody at the desk looks up for a while." }
        val slow = pack.with(pack.ops.map { if (it is Op.Narrate) Op.Narrate(long) else it })
        val way = checkNotNull(firstChoice(slow))
        assertTrue(way.ms > checkNotNull(firstChoice(pack)).ms)
        assertTrue("The rain goes on" in way.dearest.first().what, way.report(45_000))
        assertTrue("limit 45.0 s" in way.report(45_000))
    }

    @Test
    fun anEpisodeThatAsksNothingHasNoFirstChoice() {
        assertNull(firstChoice(pack.with(pack.ops.takeWhile { it !is Op.Ask } + Op.Lock("Done", true))))
    }

    private fun EpisodePack.with(ops: List<Op>) =
        EpisodePack(header, ops, interactions, pages, pins, places, assets, direction)
}

/** Plays with the real session in virtual time, from its first second to the first question. */
internal fun firstChoice(
    pack: EpisodePack,
    pace: Pace = Pace.NORMAL,
    title: TitlePack = LocalSimulation.mini.title,
): FirstChoice? {
    val time =
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    return time.use {
        time.director.intent(Intent.SetPace(pace))
        FirstChoiceClock(time.director, title, pack, time::advance).measure().also {
            time.director.intent(Intent.Close)
            time.advance(NOW)
        }
    }
}

private const val NOW = 0L
