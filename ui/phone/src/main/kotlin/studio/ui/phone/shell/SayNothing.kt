package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import studio.engine.query.takesSilence
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Nothing
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.phone.plugin.rememberAnswerPrompt

/**
 * Silence is an answer here, and nobody hears somebody who only waits. So a button says it for him, and asks once more like
 * everything he hands in. It is gone once the story has told him that silence was wrong.
 */
@Composable
internal fun sayNothing(owner: TitleSession) {
    val frame by owner.state.collectAsState()
    val open = owner.rememberAsked(frame) { now -> takesSilence(now).takeIf { it } } ?: return
    val send = owner.rememberSubmission(frame)?.takeIf { open } ?: return
    val words = Studio.lexicon.text(P63Words.SAY_NOTHING)
    key(send) {
        val prompt = rememberAnswerPrompt()
        Box(Modifier.fillMaxWidth().background(Studio.colors.surface2)) {
            if (prompt.visible) {
                prompt.Show()
            } else {
                val ask = { prompt.select(words) { send { Input.Submit(it, Nothing) } } }
                QuietButton(words, ask, Modifier.fillMaxWidth())
            }
        }
    }
}
