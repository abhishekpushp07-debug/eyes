package studio.surfaces

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.PersistentList
import studio.engine.query.OptionView
import studio.engine.query.decisionInfo
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.surfaces.card.HintSheet
import studio.surfaces.card.outcomeOrigin
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.ToolChoices

public fun sessionCard(
    owner: TitleSession,
    keywords: Set<String>,
    choices: ToolChoices? = null,
): SurfacePlugin = SessionCard(owner, keywords.toSet(), choices?.let { it::options })

/** Keep the phone's keywords, heavy-choice handling and hint controls when an image cannot be shown. */
internal fun SurfacePlugin.withVisibleRows(
    owner: TitleSession,
    rows: (SessionState) -> PersistentList<OptionView>,
): SurfacePlugin = SessionCard(owner, (this as? SessionCard)?.keywords.orEmpty(), rows)

private class SessionCard(
    private val owner: TitleSession,
    val keywords: Set<String>,
    private val options: ((SessionState) -> PersistentList<OptionView>)?,
) : SurfacePlugin {
    override val kind: String = "card"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame = owner.state.collectAsState().value
        val prompt = request.interaction
        val origin = frame.outcomeOrigin(prompt) ?: return
        // In a room some rows stand there from the beginning, and his misses add the others.
        val extra = options?.invoke(frame)?.takeIf { it.size > prompt.options.size }
        val visible = if (extra == null) request else request.copy(interaction = prompt.copy(options = extra))
        val info = remember(frame.view, prompt) { frame.decisionInfo(prompt) }
        val remaining = info?.remaining ?: NO_HINTS
        val sheet = remember(owner, origin, prompt, remaining) { HintSheet(remaining, info?.revealed) }
        val heavy = info?.heavy == true
        // The same card as long as the question is the same: with a new one goes what he was about to confirm.
        val card =
            remember(owner, visible, keywords, heavy, sheet) {
                val hint: ((SurfaceRequest) -> Unit)? =
                    if (remaining > NO_HINTS) {
                        { shown ->
                            if (shown == visible) {
                                sheet.request {
                                    owner.playFrom(owner.state.value, Input.Hint(prompt.index)) { accepted, _ ->
                                        if (!accepted) sheet.rejected()
                                    }
                                }
                            }
                        }
                    } else {
                        null
                    }
                cardSurface(keywords, heavy = { heavy }, hint = hint)
            }
        Column {
            sheet.text?.let { hint(it, sheet.remaining) }
            card.Surface(visible, host)
        }
    }
}

@Composable
private fun hint(
    message: String,
    remaining: Int,
) {
    val words = Studio.lexicon
    Text(words.text(LexKeys.HINT_TITLE), style = Studio.type.header)
    Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    Text(words.text(LexKeys.HINT_REMAINING, "count" to remaining.toString()), style = Studio.type.label)
}

private const val NO_HINTS = 0
