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
import studio.engine.sitting.tender
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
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
    /** What the machine takes on some road, for whoever tries the tables. */
    private val papers: List<Input.Submit> = emptyList(),
) {
    private val shelf = Shelf(mutableMapOf())

    /** Every paper of the road, and whether he could have laid it on his own table, against whichever line of the record. */
    val laid = mutableMapOf<Input, Boolean>()

    /** The tables that take a paper of his the moment they open, though he has chosen no line. */
    val atOnce = mutableSetOf<Int>()
    private val opened = mutableSetOf<Int>()
    private var frame: Pair<SittingView, ByteArray>? = null
    private var given = NONE
    private var last: ByteArray? = null
    private val shown = mutableMapOf<Pair<Int, Int>, SittingView>()
    private val put = linkedMapOf<Pair<Int, Int>, ByteArray>()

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
            val live =
                LiveSession(session, title, pack, time::advance) { input ->
                    lay(session, reader, input)
                    given++
                }
            val stop = live.run(hand(road), Rng(SEED), known = true).stop
            assertEquals(Stop.ENDED, stop)
        }
        val (view, bytes) = assertNotNull(frame, "Nobody saw row $closing of the sitting")
        seen = view
        saved = assertNotNull(SaveCodec.decode(bytes).getOrNull()?.current).journal
    }

    /** The robot speaks to the machine. Here a hand lays the same thing on the table of the same moment. */
    private fun lay(
        session: TitleSession,
        reader: SittingReader,
        input: Input,
    ) {
        val state = session.state.value
        val view = reader.view(state) ?: return
        val table = view.move?.ask
        if (table != null && opened.add(table) &&
            papers.any { it.interaction == table && reader.takes(state, it) }
        ) {
            atOnce += table
        }
        if (input !is Input.Submit || input.items().any { it is Target.Message }) return
        laid += input to (listOf(null) + view.record.lines.indices).any { reader.takes(state, input, it) }
    }

    private fun SittingReader.takes(
        state: SessionState,
        paper: Input.Submit,
        line: Int? = null,
    ): Boolean {
        var sent: Input? = null
        tender(state, paper.items(), line) { sent = it }
        return sent == paper
    }

    private fun Input.Submit.items(): List<Target> {
        val thing = (target as? Target.Against)?.target ?: target
        return (thing as? SetOf)?.items?.toList() ?: listOf(thing)
    }

    private fun note(
        state: SessionState,
        view: SittingView?,
    ) {
        val bytes = shelf.read(AtomicStore.MAIN)
        if (view != null) shown.putIfAbsent(given to state.view.revealed, view)
        if (bytes != null && bytes !== last) {
            last = bytes
            val current = assertNotNull(SaveCodec.decode(bytes).getOrNull()?.current)
            put[current.journal.inputs.size to current.director.revealed] = bytes
        }
        if (state.view.revealed == closing && view != null && bytes != null) frame = view to bytes
    }

    /**
     * What he sees when he puts the phone away right after each answer, and again when the room has said everything it had to
     * say to it, with what the phone had written down by then.
     */
    fun left(): List<Pair<SittingView, ByteArray>> =
        put.keys.groupBy { it.first }.values.flatMap { setOf(it.first(), it.last()) }.mapNotNull { moment ->
            shown[moment]?.let { it to put.getValue(moment) }
        }

    /** The road ends with the sitting. What is asked after that has no place in the record. */
    private fun hand(road: Road) =
        Policy<Input> { moves, done, _ ->
            val next = road.inputs.getOrNull(done.size)
            val waits = next is Input.Timeout
            val move = moves.first { (it.kind == MoveKind.WAIT) == waits }
            if (next == null) move else move.copy(input = next)
        }

    private companion object {
        const val SEED = 0L
        const val NONE = 0
    }
}
