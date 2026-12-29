package studio.surfaces.field

import android.view.SoundEffectConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import studio.engine.query.Field
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.script.model.scene.FloorPlan
import studio.script.model.story.FieldBrief
import studio.script.model.story.Order
import studio.surfaces.tool.ToolControls
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/**
 * The field kit. The brief says which of the three scenes a question is. A plan or a still the title lacks may be null.
 * [fallback] takes a question whose scene is missing.
 */
public fun fieldSurface(
    session: TitleSession,
    memory: FieldMemory,
    fallback: SurfacePlugin,
    plans: (String) -> FloorPlan?,
    stills: @Composable (AssetId) -> ImageBitmap?,
): SurfacePlugin = FieldPlugin(session, memory, fallback, plans, stills)

private class FieldPlugin(
    private val session: TitleSession,
    private val memory: FieldMemory,
    private val fallback: SurfacePlugin,
    private val plans: (String) -> FloorPlan?,
    private val stills: Stills,
) : SurfacePlugin {
    override val kind: String = Field.KIND

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        val question = request.interaction
        if (request.kind != kind || frame.interaction != question) return
        val place = frame.playback to question.index
        val first = remember(place) { Field.view(frame) }
        if (first == null) {
            fallback.Surface(request, host)
            return
        }
        key(place) {
            val play = rememberSaveable(saver = fieldSaver { open(first, it) }) { memory[place] ?: open(first) }
            SideEffect { memory[place] = play }
            scene(play, question.prompt)
            // A phone that was busy refuses an answer without a word. The order stands, and the next frame brings it again.
            LaunchedEffect(play.given, frame, host) { play.given?.let { deliver(it, frame, host) } }
        }
    }

    private fun open(
        first: Field.View,
        saved: List<String> = emptyList(),
    ): FieldPlay =
        when (val brief = first.brief) {
            is FieldBrief.Watch -> Watch.open(brief, session.state.value.view.storyClock, saved)
            is FieldBrief.Follow -> Walk(Field.view(session.state.value, saved.order()) ?: first, ::step)
            is FieldBrief.Raid -> RaidDraft(brief, saved.order().moves.associate { it.what to it.at })
        }

    @Composable
    private fun scene(
        play: FieldPlay,
        prompt: String,
    ) {
        when (play) {
            is Watch -> {
                LaunchedEffect(play) { play.run() }
                watchScene(play, prompt, stills, feel())
            }

            is Walk -> {
                followScene(play, remember(play) { plans(play.plan) }, prompt)
            }

            is RaidDraft -> {
                raidScene(play, remember(play) { plans(play.brief.plan) }, prompt)
            }
        }
    }

    /** Sound and vibration come with the finger and not with the next picture. */
    @Composable
    private fun feel(): (Roll.Reply) -> Unit {
        val player = LocalHapticPlayer.current
        val plain = LocalHapticFeedback.current
        val view = LocalView.current
        val touch = Studio.haptics
        return remember(player, plain, view, touch) {
            { reply ->
                val kept = reply == Roll.Reply.KEPT
                if (kept) view.playSoundEffect(SoundEffectConstants.CLICK)
                player?.invoke(if (kept) touch.confirm else touch.reject)
                    ?: plain.performHapticFeedback(
                        if (kept) HapticFeedbackType.Confirm else HapticFeedbackType.Reject,
                    )
            }
        }
    }

    private fun step(
        view: Field.View,
        move: Order.Move,
    ): Field.View? = Field.walk(session.state.value, view, move)

    private fun deliver(
        order: Order,
        frame: SessionState,
        host: SurfaceHost<Target>,
    ) {
        ToolControls(session, frame, host) { target ->
            Order.of(target)?.let {
                Field.run(frame, it)
            } != null
        }.submit(order.target())
    }
}
