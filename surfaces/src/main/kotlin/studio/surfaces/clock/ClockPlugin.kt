package studio.surfaces.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.TitleSession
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
        if (request.kind != kind || request.interaction != frame.interaction) return
        val index = request.interaction.index
        val you = Studio.lexicon.text(LexKeys.CHAT_YOU)
        key(frame.view, frame.playback, frame.director.focus, host, you) {
            val page by produceState<ClockAction?>(null) {
                val targets = pack.interactions[index].options.flatMap { it.targets }
                val answers =
                    ClockAnswers(
                        rows = targets.any { it !is Target.Time && it !is Target.Pick },
                        intervals = targets.any { it is Target.Time },
                    )
                val clock = ClockQuestion.open(ClockRequest(session, host, source(index, you), answers))
                value = clock?.let(::ClockAction)
                awaitDispose { clock?.close() }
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
                ) { origin ->
                    pack.takeIf { it.header.season == origin.season && it.header.episode == origin.episode }
                }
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
