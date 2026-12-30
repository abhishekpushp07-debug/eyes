package studio.ui.phone.call

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import studio.script.model.ir.Presentation
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.ownToolName
import studio.ui.phone.shell.without
import studio.ui.phone.shell.wordFor

/**
 * What somebody on the line [asks] of him for which he needs the rest of the phone. [name] is the word of its tool. [go]
 * puts the call down and opens the tool, and the call comes back by itself when the question is answered or gone.
 */
@Immutable
public class CallErrand(
    public val asks: String,
    public val name: String?,
    public val go: () -> Unit,
)

/** For the room of the call, where it cannot draw the question itself. Null: nobody asks him anything. */
public val LocalCallErrand: ProvidableCompositionLocal<CallErrand?> = compositionLocalOf { null }

@Composable
internal fun CallPlace.errand(host: AppPluginHost): CallErrand? {
    val asked = asked ?: return null
    val tool = asked.tool.orEmpty()
    val word =
        host.title.manifest.vocab.tools
            .wordFor(tool, asked.prompt)
    val name = word ?: ownToolName(tool)
    return remember(this, host, asked, name) {
        CallErrand(asked.prompt.without(word.orEmpty()), name) {
            // In this order: the phone tells at once that a tool lies over its page, and has to know that he looks at it for her.
            leaveFor(asked)
            if (asked.present == Presentation.TOOL) host.nav.showSurface(SurfaceRequest(tool, asked))
        }
    }
}
