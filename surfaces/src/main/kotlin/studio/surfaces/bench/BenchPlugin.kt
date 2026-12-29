package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.bench.Bench
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/**
 * A question about a recording, asked on the bench. [shown] are the recordings the player has been given so far; it is null
 * while nothing may be asked. A question that the bench cannot carry goes to [fallback], as in a title without a bench.
 */
public class BenchPlugin(
    private val session: TitleSession,
    private val pack: EpisodePack,
    private val phone: BenchPhone,
    private val fallback: SurfacePlugin,
    private val shown: (SessionState) -> SoundTable?,
) : SurfacePlugin {
    override val kind: String = "bench"
    private val memory = BenchMemory()

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        val question = request.interaction
        val note = remember(question.index) { pack.benchNote(question.index) }
        val table = remember(frame) { memory.shown(shown(frame)) }
        val form = memory.form(question.index, Bench.form(session, frame))
        val desk = note?.let(memory::desk)
        if (desk == null || form == null || form !in Drawn) return fallback.Surface(request, host)
        val said = LocalAnswerMiss.current
        val answer: (Target) -> Unit = { target ->
            val miss = { missed: SessionState ->
                desk.missed(target)
                memory.rooms(desk).missed(target)
                said(missed)
            }
            session.routeAnswer(frame, Input.Submit(question.index, target), miss) { host.submit(it.target) }
        }
        if (form != Bench.Form.ROOMS) return askedBench(desk, phone, form, table, answer)
        val others = remember(table, desk) { memory.beside(desk).toPersistentList() }
        if (others.isEmpty()) return fallback.Surface(request, host)
        roomsPage(memory.rooms(desk), others, phone, { Bench.sent(frame, it) }, answer)
    }

    private companion object {
        val Drawn = setOf(Bench.Form.MOMENT, Bench.Form.CLOCK, Bench.Form.ROOMS)
    }
}

/** The bench with the key that this question takes. */
@Composable
internal fun askedBench(
    desk: BenchDesk,
    phone: BenchPhone,
    form: Bench.Form,
    table: SoundTable,
    answer: (Target) -> Unit,
) {
    val hours = remember(table) { table.hours.toPersistentList() }
    benchScreen(desk, phone, hours) {
        if (form == Bench.Form.CLOCK) {
            clockBar(desk.clock, answer)
        } else {
            markBar(desk, { answer(Bench.moment(desk.bench.note, it)) })
        }
    }
}

/** Says when the recording began before it answers with it. Until an hour is laid there is nothing to say. */
@Composable
internal fun clockBar(
    clock: SoundClock?,
    answer: (Target) -> Unit,
) {
    Box(Modifier.fillMaxWidth().heightIn(min = barHeight())) {
        if (clock != null) {
            val began = Studio.lexicon.text(P62Words.BEGAN, "time" to clock.begins.format())
            PrimaryButton(began, { answer(clock.answer) }, Modifier.fillMaxWidth())
        }
    }
}

/** The recording a question is about, or null when it names none. */
internal fun EpisodePack.benchNote(question: Int): AssetId? {
    val pc = ops.indexOfFirst { it is Op.Ask && it.interaction == question }
    val named = direction["choice.$pc"]?.get("reference") as? JsonPrimitive ?: return null
    return AssetId.of(named.content).getOrNull()
}
