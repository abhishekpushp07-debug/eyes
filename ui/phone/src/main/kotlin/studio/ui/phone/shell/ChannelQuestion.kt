package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import studio.engine.query.InteractionView
import studio.engine.query.Watch
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.FieldTable
import studio.script.model.words.P53Words
import studio.script.model.words.P61Words
import studio.script.model.words.P65Words
import studio.ui.kit.Studio
import studio.ui.phone.plugin.AppRoute

private const val CHANNEL = "channel"
private const val DEVICES = "devices"
private const val LEAK = "leak"

/**
 * Words that can go more than one way stand in the composer of the conversation they were asked in, like every other reply.
 * There the phone has nothing to add. Everywhere else the bar leads back to them.
 */
internal fun PhoneInstallation.inComposer(
    prompt: InteractionView,
    state: PhoneUiState<AppRoute>,
): Boolean {
    val here = (state.current as? PhoneRoute.App)?.route?.thread ?: return false
    val asked = Watch.channel(owner.state.value)?.takeIf { it.question == prompt.index } ?: return false
    return prompt.context == OpContext.InThread(here) && Target.Thread(here) in asked.ways
}

/**
 * They explain themselves, so no introduction comes first. What does not lie in the composer comes by itself, once. The
 * page of devices comes to somebody who followed its notice, [here]. For anybody else the bar leads to it.
 */
@Composable
internal fun toIntroduce(
    prompt: InteractionView?,
    here: PhoneRoute<AppRoute>,
    open: (String) -> Unit,
): InteractionView? {
    val followed = (here as? PhoneRoute.App)?.route?.openedFromNotice == true
    val alone =
        prompt?.takeIf {
            (it.tool == DEVICES && followed) || (it.tool == CHANNEL && it.context !is OpContext.InThread)
        }
    LaunchedEffect(alone?.index) { alone?.tool?.let(open) }
    return prompt?.takeIf { it.tool != CHANNEL && it.tool != DEVICES }
}

/** What the button of the bar says when the title has no name for it. */
@Composable
internal fun ownToolName(kind: String): String? =
    when (kind) {
        CHANNEL -> Studio.lexicon.text(P53Words.WAYS)
        DEVICES -> Studio.lexicon.text(P53Words.DEVICES)
        LEAK -> Studio.lexicon.text(P61Words.LEAK_OPEN)
        FieldTable.TABLE.name -> Studio.lexicon.text(P65Words.OPEN)
        else -> null
    }
