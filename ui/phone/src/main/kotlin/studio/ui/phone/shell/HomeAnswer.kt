package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import studio.engine.query.acceptsAppAnswer
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.ui.phone.plugin.AnswerPrompt
import studio.ui.phone.plugin.rememberAnswerPrompt

internal val LocalHomeAnswer = compositionLocalOf<HomeAnswer?> { null }

/** The launcher knows the accepted kind only. Icons cannot tell which choice will succeed. */
@Stable
internal class HomeAnswer(
    val prompt: AnswerPrompt,
    val select: (HomeApp) -> Unit,
)

@Composable
internal fun homeAnswer(
    session: PhoneSession,
    onHome: () -> Boolean,
): HomeAnswer? {
    if (!onHome()) return null
    val owner = session.owner
    val asked = owner.rememberAsked { frame -> frame.takeIf { acceptsAppAnswer(it) } }
    val send = asked?.let { owner.rememberSubmission(it) } ?: return null
    return key(send) {
        val prompt = rememberAnswerPrompt()
        HomeAnswer(prompt) { app ->
            if (onHome()) {
                prompt.select(app.label) { if (onHome()) send { Input.Submit(it, Target.App(app.id)) } }
            }
        }
    }
}

internal fun PhoneUiState<*>.canAnswerAtHome(): Boolean =
    !locked && current == PhoneRoute.Home && modal == null && scene == null
