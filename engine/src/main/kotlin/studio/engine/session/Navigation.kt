package studio.engine.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import studio.engine.director.Cue
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.RevealLoop
import studio.engine.director.Sleeper
import studio.engine.director.TimePolicy
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

internal class ActiveEpisode(
    val scope: CoroutineScope,
    val loop: RevealLoop,
    val sends: Channel<Unit>,
) {
    fun observe(post: (Cue?) -> Unit) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { loop.state.collect { post(null) } }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { loop.cues.collect { post(it) } }
    }

    fun close() {
        loop.close()
        scope.cancel()
        sends.cancel()
    }
}

internal fun DirectorState.canTapSend(seq: Int): Boolean =
    (composing != null && mode == DirectorMode.REVEALING) || accepts(Input.Send, seq)

internal val Input.bookmarkSeq: Int?
    get() =
        when (this) {
            is Input.SavePin -> seq
            is Input.DropPin -> seq
            else -> null
        }

/** The earlier episode that a pin is taken from or given back to. Its rows are all revealed. */
internal val Input.earlier: Int?
    get() =
        when (this) {
            is Input.SavePin -> episode
            is Input.DropPin -> episode
            else -> null
        }

internal fun DirectorState.accepts(
    input: Input,
    world: World,
): Boolean {
    val row = input.bookmarkSeq ?: return accepts(input, world.seq)
    return (input.earlier != null || row <= revealed) && interactive()
}

internal fun DirectorState.accepts(
    input: Input,
    seq: Int,
): Boolean =
    interactive() && revealed == seq &&
        when (input) {
            Input.Send -> mode == DirectorMode.IDLE && ready != null
            is Input.Fill, is Input.Timeout -> mode == DirectorMode.IDLE
            else -> true
        }

internal fun RevealLoop.navigate(intent: Intent) {
    when (intent) {
        is Intent.Focus -> focus(intent.ctx)
        is Intent.Unlock -> unlock(intent.notice)
        is Intent.SetPace -> setPace(intent.pace)
        is Intent.Covered -> covered(intent.on)
        Intent.Hurry -> hurry()
        Intent.ClearGate -> clearGate()
        else -> leaveOrReturn(intent)
    }
}

private fun RevealLoop.leaveOrReturn(intent: Intent) {
    when (intent) {
        Intent.Pause -> pause()
        Intent.Resume -> resume()
        Intent.Return -> returned()
        else -> error("Expected a playback command")
    }
}

internal class SessionDirector(
    private val title: TitlePack,
    private val clock: WallClock,
    private val sleeper: Sleeper,
    private var autoSend: Boolean,
    private val expire: (CoroutineScope, Int) -> Unit,
) {
    fun setAutoSend(
        loop: RevealLoop,
        enabled: Boolean,
    ) {
        autoSend = enabled
        loop.setAutoSend(enabled)
    }

    private var policy = TimePolicy.Standard

    /** Who runs the clocks is a setting of the player. It also holds in the next episode, and before his next tap. */
    suspend fun setTimePolicy(
        loop: RevealLoop,
        policy: TimePolicy,
    ) {
        this.policy = policy
        loop.setTimePolicy(policy)
        loop.sync()
    }

    fun start(
        parent: CoroutineScope,
        episode: EpisodePack,
        gate: Gate?,
        boot: Restored?,
        submit: (CoroutineScope) -> Unit,
    ): ActiveEpisode {
        val owner = CoroutineScope(parent.coroutineContext + Job(parent.coroutineContext[Job]))
        val sends = Channel<Unit>(Channel.CONFLATED)
        val director =
            RevealLoop(
                scope = owner,
                title = title,
                pack = episode,
                clock = clock,
                sleeper = sleeper,
                autoSend = autoSend,
                gate = gate,
                restored = boot?.point,
                send = {
                    sends.trySend(Unit)
                    submit(owner)
                },
                expire = { interaction -> expire(owner, interaction) },
            )
        director.setTimePolicy(policy)
        return ActiveEpisode(owner, director, sends)
    }
}
