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
import studio.engine.vm.Input
import studio.engine.vm.endingBookmark
import studio.engine.world.World
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

internal class ActiveEpisode(
    val scope: CoroutineScope,
    val loop: RevealLoop,
    val sends: Channel<Unit>,
) {
    private val bookmarks = linkedSetOf<Input.SavePin>()

    // Journals replay the most recent step. Never replace a partially revealed step with a bookmark.
    fun defer(
        input: Input,
        world: World,
    ): Boolean {
        val screen = loop.state.value
        if (input !is Input.SavePin || input.seq > screen.revealed || screen.revealed >= world.seq) return false
        if (world.endingBookmark(input)) return false
        if (screen.locked || screen.gate != null || screen.mode == DirectorMode.PAUSED) return false
        bookmarks.add(input)
        return true
    }

    fun takeBookmarks(seq: Int): List<Input.SavePin> {
        if (bookmarks.isEmpty() || !loop.state.value.acceptsBookmark(seq)) return emptyList()
        return bookmarks.toList().also { bookmarks.clear() }
    }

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

internal fun DirectorState.accepts(
    input: Input,
    world: World,
): Boolean {
    if (input is Input.SavePin && input.seq > revealed) return false
    if (input is Input.DropPin && input.seq > revealed) return false
    return accepts(input, if (world.endingBookmark(input)) revealed else world.seq)
}

internal fun DirectorState.accepts(
    input: Input,
    seq: Int,
): Boolean =
    acceptsBookmark(seq) &&
        when (input) {
            Input.Send -> mode == DirectorMode.IDLE && ready != null
            is Input.Fill, is Input.Timeout -> mode == DirectorMode.IDLE
            else -> true
        }

private fun DirectorState.acceptsBookmark(seq: Int): Boolean =
    !locked && gate == null && revealed == seq && mode != DirectorMode.PAUSED && mode != DirectorMode.ENDED

internal fun RevealLoop.navigate(intent: Intent) {
    when (intent) {
        is Intent.Focus -> focus(intent.ctx)
        is Intent.Unlock -> unlock(intent.notice)
        is Intent.SetPace -> setPace(intent.pace)
        Intent.Hurry -> hurry()
        Intent.Resume -> resume()
        Intent.Pause -> pause()
        Intent.ClearGate -> clearGate()
        else -> error("Expected a playback command")
    }
}

internal class SessionDirector(
    private val title: TitlePack,
    private val clock: WallClock,
    private val sleeper: Sleeper,
    private var autoSend: Boolean,
) {
    fun setAutoSend(
        loop: RevealLoop,
        enabled: Boolean,
    ) {
        autoSend = enabled
        loop.setAutoSend(enabled)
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
            )
        return ActiveEpisode(owner, director, sends)
    }
}
