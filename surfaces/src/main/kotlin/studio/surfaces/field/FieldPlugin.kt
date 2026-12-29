package studio.surfaces.field

import android.view.SoundEffectConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.flow.filterNotNull
import studio.engine.query.Field
import studio.engine.session.Intent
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
 * What a title brings for its scenes. A plan or a still that it lacks is null. [voice] plays the voice of a call and
 * comes back when it is over; the words stand there without it.
 */
public class FieldMedia(
    internal val plans: (String) -> FloorPlan?,
    internal val stills: @Composable (AssetId) -> ImageBitmap?,
    internal val voice: @Composable () -> suspend (AssetId) -> Unit = { {} },
)

/**
 * The field kit. The brief says which of the three scenes a question is. [fallback] takes a question whose scene is
 * missing.
 */
public fun fieldSurface(
    session: TitleSession,
    memory: FieldMemory,
    fallback: SurfacePlugin,
    media: FieldMedia,
): SurfacePlugin = FieldPlugin(session, memory, fallback, media)

private class FieldPlugin(
    private val session: TitleSession,
    private val memory: FieldMemory,
    private val fallback: SurfacePlugin,
    private val media: FieldMedia,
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
            val play =
                rememberSaveable(saver = fieldSaver { open(first, frame, it) }) { memory[place] ?: open(first, frame) }
            SideEffect { memory[place] = play }
            val run = remember(play.given, frame) { play.given?.let { Field.run(frame, it) } }
            if (run == null) keep(play, frame)
            tell(play, run)
            show(play, run, question.prompt)
            // A phone that was busy refuses an answer without a word. The order stands, and the next frame brings it again.
            val answer = play.given.takeIf { run != null && play.over(run) }
            LaunchedEffect(answer, frame, host) { answer?.let { deliver(it, frame, host) } }
        }
    }

    /** One effect for the whole scene, so that a new step never cuts off a voice. A walk talks on the way. */
    @Composable
    private fun tell(
        play: FieldPlay,
        run: Field.Run?,
    ) {
        val told by rememberUpdatedState(run ?: (play as? Walk)?.view?.run)
        val voice by rememberUpdatedState(media.voice())
        LaunchedEffect(play) { snapshotFlow { told }.filterNotNull().collect { play.tell(it) { call -> voice(call) } } }
    }

    @Composable
    private fun show(
        play: FieldPlay,
        run: Field.Run?,
        prompt: String,
    ) {
        if (run != null && play is RaidDraft) {
            runStage(play, run, remember(play) { media.plans(play.brief.plan) })
        } else {
            scene(play, run, prompt)
        }
    }

    /** What is kept is the only truth. An order that was given is given again, and then it is shown again. */
    private fun open(
        first: Field.View,
        frame: SessionState,
        elapsedMs: Long = START,
    ): FieldPlay {
        val play =
            when (val brief = first.brief) {
                is FieldBrief.Watch -> Watch.open(brief, frame.view.storyClock, first.order, elapsedMs)
                is FieldBrief.Follow -> Walk(first, ::step)
                is FieldBrief.Raid -> RaidDraft(brief, first.order.moves.associate { it.what to it.at })
            }
        if (Field.run(frame, first.order) != null) play.give()
        return play
    }

    /** After each step, and again with the next frame while the session has not taken it. */
    @Composable
    private fun keep(
        play: FieldPlay,
        frame: SessionState,
    ) {
        val given = play.given != null
        val order = play.given ?: play.order
        LaunchedEffect(order, given, frame) {
            if (given || Field.view(frame)?.order != order) {
                session.intent(Intent.KeepOrder(frame.playback, order, given))
            }
        }
    }

    @Composable
    private fun scene(
        play: FieldPlay,
        run: Field.Run?,
        prompt: String,
    ) {
        when (play) {
            is Watch -> {
                LaunchedEffect(play) { play.run() }
                watchScene(play, prompt, media.stills, run?.calls().orEmpty().take(play.voices.said), feel())
            }

            is Walk -> {
                followScene(play, remember(play) { media.plans(play.plan) }, prompt)
            }

            is RaidDraft -> {
                raidScene(play, remember(play) { media.plans(play.brief.plan) }, prompt)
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
            Order.of(target)?.let { Field.view(frame, it) } != null
        }.submit(order.target())
    }

    private companion object {
        const val START = 0L
    }
}
