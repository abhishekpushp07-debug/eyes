package studio.surfaces.field

import android.view.SoundEffectConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.flow.filterNotNull
import studio.engine.director.TimePolicy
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
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.Steady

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
 * missing. [time] is what the player has said about clocks, or his phone for him: whoever asked for more of it gets the
 * scenes without a clock. The policy of the session does not say it, for before the first countdown every clock stands.
 */
public fun fieldSurface(
    session: TitleSession,
    fallback: SurfacePlugin,
    media: FieldMedia,
    time: @Composable () -> TimePolicy,
): SurfacePlugin = FieldPlugin(session, fallback, media, time)

private class FieldPlugin(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
    private val media: FieldMedia,
    private val time: @Composable () -> TimePolicy,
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
        val place = remember(frame.playback, question.index) { Any() }
        val first = remember(place) { Field.view(frame) }
        if (first == null) {
            fallback.Surface(request, host)
            return
        }
        var chosen by chosenForm(frame)
        // His plan comes back under the same name in every process. A number of this evening would be another one there.
        key(Steady(place)) {
            val play = rememberSaveable(saver = fieldSaver { open(first, frame) }) { open(first, frame) }
            val run = remember(play.given, frame) { play.given?.let { Field.run(frame, it) } }
            if (run == null) keep(play, frame)
            val form = chosen ?: suitedForm(time())
            val next = pace(play, run, form)
            fieldPage(form, { chosen = it }) { scene(play, run, question.prompt, form, next) }
            // A phone that was busy refuses an answer without a word. The order stands, and the next frame brings it again.
            val answer = play.given.takeIf { run != null && play.over(run) }
            LaunchedEffect(answer, frame, host) { answer?.let { deliver(it, frame, host) } }
        }
    }

    /**
     * Lets time pass, and gives back how he goes on by himself: always where no clock runs, and after a call that stood in
     * front of the scene. Behind it nothing passes and nobody speaks, and only his own touch lets it go on.
     */
    @Composable
    private fun pace(
        play: FieldPlay,
        run: Field.Run?,
        form: FieldForm,
    ): (() -> Unit)? {
        val behind = LocalGlass.current?.called == true
        var rests by remember(play.given) { mutableStateOf(false) }
        SideEffect { if (behind && form.clock && play.runs) rests = true }
        if (!behind && !(rests && form.clock)) {
            if (play is Watch && form.clock) LaunchedEffect(play) { play.run() }
            tell(play, run, form)
        }
        return when {
            !form.clock -> { { play.next(run) } }
            rests -> { { rests = false } }
            else -> null
        }
    }

    /** One effect for the whole scene, so that a new step never cuts off a voice. A walk talks on the way. */
    @Composable
    private fun tell(
        play: FieldPlay,
        run: Field.Run?,
        form: FieldForm,
    ) {
        val told by rememberUpdatedState(run ?: (play as? Walk)?.view?.run)
        val voice by rememberUpdatedState(media.voice())
        LaunchedEffect(play, form.clock) {
            snapshotFlow { told }.filterNotNull().collect { play.tell(it, { call -> voice(call) }, slow = !form.clock) }
        }
    }

    /** What is kept is the only truth. An order that was given is given again, and then it is shown again. */
    private fun open(
        first: Field.View,
        frame: SessionState,
    ): FieldPlay {
        val play =
            when (val brief = first.brief) {
                is FieldBrief.Watch -> Watch.open(brief, frame.view.storyClock, first.order)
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

    /** A form in words is the scene without its pictures. The walk and the plan of a raid are that already without a plan. */
    @Composable
    private fun scene(
        play: FieldPlay,
        run: Field.Run?,
        prompt: String,
        form: FieldForm,
        next: (() -> Unit)?,
    ) {
        when (play) {
            is Watch -> watch(play, run, prompt, form, next)
            is Walk -> followScene(play, plan(play, play.plan, form), prompt)
            is RaidDraft -> raid(play, run, prompt, form, next)
        }
    }

    @Composable
    private fun plan(
        play: FieldPlay,
        id: String,
        form: FieldForm,
    ): FloorPlan? = if (form.pictures) remember(play) { media.plans(id) } else null

    @Composable
    private fun watch(
        play: Watch,
        run: Field.Run?,
        prompt: String,
        form: FieldForm,
        next: (() -> Unit)?,
    ) {
        val calls = run?.calls().orEmpty().take(play.voices.said)
        val hands = Hands(next, feel())
        if (form.pictures) {
            watchScene(play, prompt, media.stills, calls, hands)
        } else {
            watchWords(play, prompt, calls, hands)
        }
    }

    @Composable
    private fun raid(
        play: RaidDraft,
        run: Field.Run?,
        prompt: String,
        form: FieldForm,
        next: (() -> Unit)?,
    ) {
        val plan = plan(play, play.brief.plan, form)
        when {
            run == null -> raidScene(play, plan, prompt)
            form.pictures -> runStage(play, run, plan, next)
            else -> runWords(play, run, next)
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
}
