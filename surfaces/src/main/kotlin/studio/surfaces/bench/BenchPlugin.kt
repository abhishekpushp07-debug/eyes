package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.questionFrame

/**
 * A question about a recording, asked on the bench. A question that the bench cannot carry goes to [fallback], as in a title
 * without a bench.
 */
public class BenchPlugin(
    private val session: TitleSession,
    private val pack: EpisodePack,
    private val phone: BenchPhone,
    private val fallback: SurfacePlugin,
    private val memory: BenchMemory,
) : SurfacePlugin {
    override val kind: String = "bench"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        val question = request.interaction
        val note = remember(question.index) { pack.benchNote(question.index) }
        val table = remember(frame) { memory.shown(Bench.revealed(session, frame)) }
        val form = memory.form(question.index, Bench.form(session, frame))
        val desk = note?.let(memory::desk)
        if (desk == null || form == null || !desk.bench.carries(form)) {
            return fallback.Surface(request, host)
        }
        val said = LocalAnswerMiss.current
        val answer: (Target) -> Unit = { target ->
            val miss = { missed: SessionState ->
                desk.missed(target)
                said(missed)
            }
            session.routeAnswer(frame, Input.Submit(question.index, target), miss) { host.submit(it.target) }
        }
        val others = remember(table, desk) { memory.beside(desk).toPersistentList() }
        if (form == Bench.Form.ROOMS && others.isEmpty()) return fallback.Surface(request, host)
        // The bar of the phone goes when a page lies over it, and the question has to stay in sight.
        questionFrame(question.prompt, kind) {
            if (form == Bench.Form.ROOMS) {
                roomsPage(memory.rooms(desk), others, phone, { Bench.sent(frame, it) }, answer)
            } else {
                memory.begin(question.index, desk)
                askedBench(desk, phone, form, table, answer)
            }
        }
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
    // The head belongs to the question about a side. Without it nothing could bring a turned one back.
    LaunchedEffect(desk, form) { if (form != Bench.Form.SIDE) desk.set(desk.hands.turned(Hands.NONE)) }
    benchScreen(desk, phone, hours, form == Bench.Form.CLOCK) { words ->
        when (form) {
            Bench.Form.SIDE -> askedSide(desk, words.head, answer)
            Bench.Form.CLOCK -> clockBar(desk, answer)
            else -> markBar(desk, { answer(Bench.moment(desk.bench.note, it)) })
        }
    }
}

/** The key says the side to which the head looks, and stands there. */
@Composable
internal fun askedSide(
    desk: BenchDesk,
    coach: PullCoach = PullCoach.Over,
    answer: (Target) -> Unit,
) = turnBar({ desk.hands }, desk::set, coach) { side, here -> sideKey(desk, side, here, answer) }

@Composable
private fun sideKey(
    desk: BenchDesk,
    side: SoundSide,
    here: Boolean,
    answer: (Target) -> Unit,
) {
    val target = Bench.side(desk.bench.note, side)
    val from = if (side == SoundSide.LEFT) P62Words.FROM_LEFT else P62Words.FROM_RIGHT
    answerKey(Studio.lexicon.text(from), desk.wrong(target), here) { answer(target) }
}

/** Says when the recording began before it answers with it. Until an hour is laid there is nothing to say. */
@Composable
internal fun clockBar(
    desk: BenchDesk,
    answer: (Target) -> Unit,
) {
    Box(Modifier.fillMaxWidth().heightIn(min = barHeight(lines = NEXT))) {
        val clock = desk.clock ?: return@Box
        val label = Studio.lexicon.text(P62Words.ANSWER, "place" to clock.begins.format())
        answerKey(label, desk.wrong(clock.answer)) { answer(clock.answer) }
    }
}

/** The recording a question is about, or null when it names none. */
internal fun EpisodePack.benchNote(question: Int): AssetId? {
    val pc = ops.indexOfFirst { it is Op.Ask && it.interaction == question }
    val named = direction["choice.$pc"]?.get("reference") as? JsonPrimitive ?: return null
    return AssetId.of(named.content).getOrNull()
}
