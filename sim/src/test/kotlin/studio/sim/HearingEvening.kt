package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStorage
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.engine.sitting.SittingView
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A road played on the real session by somebody who taps, up to the row [closing]. */
internal class HearingEvening(
    title: TitlePack,
    pack: EpisodePack,
    road: Road,
    private val closing: Int,
) {
    private val shelf = Shelf(mutableMapOf())
    private var frame: Pair<SittingView, ByteArray>? = null

    /** The sitting on the screen when that row had come, with the record written on line by line the whole evening. */
    val seen: SittingView

    /** What the phone had put down by itself at that moment. */
    val saved: Journal

    init {
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                val storage = SessionStorage(AtomicStore(shelf), dispatcher)
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher, storage = storage)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            val reader = SittingReader(session)
            time.observe(session.state) { note(it, reader.view(it)) }
            session.intent(Intent.SetPace(Pace.FAST))
            val stop = LiveSession(session, title, pack, time::advance).run(hand(road), Rng(SEED)).stop
            assertEquals(Stop.ENDED, stop)
        }
        val (view, bytes) = assertNotNull(frame, "Nobody saw row $closing of the sitting")
        seen = view
        saved = assertNotNull(SaveCodec.decode(bytes).getOrNull()?.current).journal
    }

    private fun note(
        state: SessionState,
        view: SittingView?,
    ) {
        val bytes = shelf.read(AtomicStore.MAIN)
        if (state.view.revealed == closing && view != null && bytes != null) frame = view to bytes
    }

    /** The road ends with the sitting. What is asked after that has no place in the record. */
    private fun hand(road: Road) =
        Policy<Input> { moves, done, _ ->
            val next = road.inputs.getOrNull(done.size)
            if (next == null) moves.first() else moves.first().copy(input = next)
        }

    private companion object {
        const val SEED = 0L
    }
}
