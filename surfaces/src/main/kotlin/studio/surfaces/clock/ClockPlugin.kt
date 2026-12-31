package studio.surfaces.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.clockInputs
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import studio.script.model.pack.TitlePack
import studio.surfaces.clockLabel
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

public fun clockSurface(
    session: TitleSession,
    title: TitlePack,
    pack: EpisodePack,
): SurfacePlugin = ClockPlugin(session, title, pack, null)

public fun clockSurface(
    session: TitleSession,
    title: TitlePack,
    pack: EpisodePack,
    renderInfo: @Composable (VisibleInfo) -> Unit,
): SurfacePlugin = ClockPlugin(session, title, pack, renderInfo)

private class ClockPlugin(
    private val session: TitleSession,
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val renderInfo: (@Composable (VisibleInfo) -> Unit)?,
) : SurfacePlugin {
    override val kind = "clock"
    private val closed = FileDirectory(emptyList(), emptyList())

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        val prompt = request.interaction
        if (request.kind != kind || prompt != frame.interaction) return
        val you = Studio.lexicon.text(LexKeys.CHAT_YOU)
        val miss = LocalAnswerMiss.current
        val mark =
            remember(session, frame.playback, frame.view, frame.director.focus, frame.decisionContext, prompt) {
                IntervalStart()
            }
        // A banner that goes makes a new frame as well. The page is built anew only when the story stands elsewhere, or a
        // finger that is already down would lose its touch.
        key(frame.playback, frame.status, frame.view, frame.director, host, you, miss) {
            val page by produceState<ClockAction?>(null) {
                val allowed = session.clockInputs(frame) ?: return@produceState
                val answers = ClockAnswers(allowed.rows, allowed.intervals)
                val receiver = ClockDelivery(session, prompt.index, host, miss)
                val clock = ClockQuestion.open(ClockRequest(session, receiver, source(prompt.index, you), answers))
                mark.restore(clock)
                value = clock?.let(::ClockAction)
                awaitDispose { mark.retire(clock) }
            }
            val style =
                ClockStyle(
                    Studio.type.title.copy(color = Studio.colors.onSurfaceHigh),
                    Studio.type.body.copy(color = Studio.colors.onSurfaceMedium),
                    Studio.type.label.copy(color = Studio.colors.accent),
                    Studio.lexicon.text(LexKeys.CLOCK_CHOOSE),
                    Studio.lexicon.text(LexKeys.CLOCK_MINUTES),
                )
            page?.let {
                clockPanel(
                    it,
                    style,
                    Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space12),
                    renderInfo,
                )
            }
        }
    }

    private fun source(
        index: Int,
        you: String,
    ): ClockSource? {
        val pc = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == index }
        val reference = (pack.direction["choice.$pc"]?.get("artifact") as? JsonPrimitive)?.content ?: return null
        val id = reference.substringAfter('(').substringBeforeLast(')')
        return when (reference.substringBefore('(')) {
            "info" -> {
                ClockSource.Info(ThreadId(id)) { contact ->
                    title.cast.contacts
                        .firstOrNull { it.id == contact }
                        .clockLabel(you)
                }
            }

            "log", "doc" -> {
                ClockSource.File(
                    title,
                    AssetId(id),
                    { session.revealedFiles(session.state.value) ?: closed },
                ) { pack }
            }

            "pins" -> {
                val contexts =
                    title.cast.threads.map { OpContext.InThread(it.id) } +
                        title.manifest.apps.map { OpContext.InApp(it.id) } + OpContext.InScene
                ClockSource.Pins(id.split(',').map(::PinId), contexts) { pin ->
                    pack.pins.singleOrNull { it.id == pin }?.description
                }
            }

            else -> {
                null
            }
        }
    }
}

/** Keep the mounted host alive on a local miss so the same clock can accept a corrected interval. */
private class ClockDelivery(
    private val session: TitleSession,
    private val question: Int,
    private val host: SurfaceHost<Target>,
    private val miss: (SessionState) -> Unit,
) : SurfaceHost<Target> by host {
    override fun submit(target: Target) {
        session.routeAnswer(session.state.value, Input.Submit(question, target), miss) { host.submit(it.target) }
    }
}

/** Keep only a pending interval. Discard the action and label after submission. */
private class IntervalStart {
    private var pending: Pair<ClockDot, List<ClockStatement>>? = null

    fun retire(clock: ClockQuestion?) {
        pending = clock?.start?.let { it to clock.statements }
        clock?.close()
    }

    fun restore(clock: ClockQuestion?) {
        val (dot, rows) = pending ?: return
        pending = null
        if (clock != null && rows == clock.statements && dot in clock.dots) clock.selectStart(dot)
    }
}
