package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundTable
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
        val desk = note?.let { memory.desk(it) { shown(frame)?.benches.orEmpty() } }
        if (desk == null) return fallback.Surface(request, host)
        val said = LocalAnswerMiss.current

        fun answer(target: Target) {
            val miss = { missed: SessionState ->
                desk.missed()
                said(missed)
            }
            session.routeAnswer(frame, Input.Submit(question.index, target), miss) { host.submit(it.target) }
        }
        val form = BenchForm { markBar(desk, { at -> answer(Moment(desk.bench.note, SoundBench.frameAt(at))) }) }
        benchScreen(desk, phone, memory, form)
    }
}

/** The recording a question is about, or null when it names none. */
internal fun EpisodePack.benchNote(question: Int): AssetId? {
    val pc = ops.indexOfFirst { it is Op.Ask && it.interaction == question }
    val named = (direction["choice.$pc"]?.get("artifact") as? JsonPrimitive)?.content.orEmpty()
    if (named.substringBefore('(') != "note") return null
    return AssetId.of(named.substringAfter('(').substringBeforeLast(')')).getOrNull()
}
