package studio.surfaces.unlock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.mapNotNull
import studio.engine.query.LockView
import studio.engine.query.lockView
import studio.engine.query.routeAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.script.model.story.LockPad
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/** The lock of a phone, a folder or an album. */
public fun unlockSurface(session: TitleSession): SurfacePlugin = UnlockPlugin(session)

private class UnlockPlugin(
    private val session: TitleSession,
) : SurfacePlugin {
    override val kind = "unlock"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        val index = request.interaction.index
        if (request.kind != kind || request.interaction != frame.interaction) return
        // A frame that was overtaken meanwhile says nothing. The glass and the digits on it stay as they are.
        val locks = remember(frame.playback, index) { session.state.mapNotNull(session::lockView) }
        val lock = locks.collectAsState(session.lockView(frame)).value ?: return
        key(frame.playback, index, lock.answers) {
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { pad(lock, index, host) }
        }
    }

    @Composable
    private fun pad(
        lock: LockView,
        question: Int,
        host: SurfaceHost<Target>,
    ) {
        val pattern = lock.pad.kind == LockPad.Kind.PATTERN
        // A pattern never tells its length, so the glass does not learn it either.
        val length = if (pattern) LockPad.SHORTEST else lock.pad.length
        var state by remember { mutableStateOf(PadState(pattern, length)) }
        val miss = LocalAnswerMiss.current
        val send: (String) -> Unit = send@{ code ->
            val answer = Input.Submit(question, Target.Text(code))
            val refused = { frame: SessionState ->
                miss(frame)
                // A wrong code takes its minutes on this phone like everything else that is tried on it.
                session.intent(Intent.Look(frame.playback, Target.Text(code)))
                state = state.refuse(code)
            }
            // False: the story has moved on, and the next frame shows what it wants now.
            if (!session.routeAnswer(session.state.value, answer, refused) { host.submit(it.target) }) return@send
        }
        val edit = { step: (PadState) -> PadState -> state = step(state.knowing(lock.tried)) }
        unlockPad(PadFace(lock.pad, lock.minutes), state.knowing(lock.tried), edit, send, Modifier.fillMaxSize())
    }
}
