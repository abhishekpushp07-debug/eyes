package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost

/** Takes what he hands in from a tool. [miss] hears of it when no writer has named it, so that the tool can mark it. */
public typealias ToolAnswer = (answer: Input.Submit, miss: (SessionState) -> Unit) -> Unit

/**
 * The way of an answer out of a tool to the phone that holds it. It goes to the story as it stands when it listens, so a line
 * that is told under his finger takes nothing from him. Until then the [question] is open, his work lies where he left it,
 * and what he hands in next takes the place of what still waits.
 */
@Composable
public fun TitleSession.rememberToolAnswer(
    question: Int,
    host: SurfaceHost<Target>,
): ToolAnswer {
    val playback = remember(this, question) { state.value.playback }
    val yes = rememberYes(playback, question)
    return remember(yes, host) {
        { answer, miss -> yes?.invoke { now -> routeAnswer(now, answer, miss) { host.submit(it.target) } } }
    }
}
