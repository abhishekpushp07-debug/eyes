package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.acceptsAppAnswer
import studio.engine.query.submitAnswer
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.ui.phone.plugin.AnswerPrompt
import studio.ui.phone.plugin.rememberAnswerPrompt

internal val LocalHomeAnswer = compositionLocalOf<HomeAnswer?> { null }

/** The launcher knows the accepted kind only. No icon knows whether it is the right answer. */
@Stable
internal class HomeAnswer(
    val prompt: AnswerPrompt,
    val select: (HomeApp) -> Unit,
)

@Composable
internal fun homeAnswer(
    owner: TitleSession,
    onHome: () -> Boolean,
): HomeAnswer? {
    if (!onHome()) return null
    val changes =
        remember(owner) {
            owner.state.map { it.takeIf(owner::acceptsAppAnswer) }.distinctUntilChanged()
        }
    val current by changes.collectAsState(owner.state.value.takeIf(owner::acceptsAppAnswer))
    val frame = current ?: return null
    val index = frame.interaction?.index ?: return null
    val miss = LocalAnswerMiss.current
    return key(owner, frame) {
        val prompt = rememberAnswerPrompt()
        HomeAnswer(prompt) { app ->
            if (onHome() && owner.state.value === frame) {
                prompt.select(app.label) {
                    if (onHome()) owner.submitAnswer(frame, Input.Submit(index, Target.App(app.id)), miss)
                }
            }
        }
    }
}

internal fun PhoneUiState<*>.canAnswerAtHome(): Boolean =
    !locked && current == PhoneRoute.Home && modal == null && scene == null
