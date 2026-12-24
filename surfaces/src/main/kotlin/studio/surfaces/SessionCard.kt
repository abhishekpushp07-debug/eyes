package studio.surfaces

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import studio.engine.query.decisionInfo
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
): SurfacePlugin = SessionCard(owner, keywords.toSet(), choices)

private class SessionCard(
    private val owner: TitleSession,
    private val keywords: Set<String>,
    private val choices: ToolChoices?,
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
        val extra = choices?.takeIf { prompt.options.isEmpty() }?.options(frame)
        val visible = if (extra.isNullOrEmpty()) request else request.copy(interaction = prompt.copy(options = extra))
        val info = remember(frame.view, prompt) { frame.decisionInfo(prompt) }
        val sheet =
            remember(owner, frame.view, origin, prompt) { HintSheet(info?.remaining ?: NO_HINTS, info?.revealed) }
        val card =
            remember(info, visible, owner, keywords, frame) {
                val hint: ((SurfaceRequest) -> Unit)? =
                    if (sheet.remaining > NO_HINTS) {
                        { shown ->
                            if (shown == visible) {
                                sheet.request {
                                    owner.playFrom(frame, Input.Hint(prompt.index)) { accepted, _ ->
                                        if (!accepted) sheet.rejected()
                                    }
                                }
                            }
                        }
                    } else {
                        null
                    }
                cardSurface(keywords, heavy = { info?.heavy == true }, hint = hint)
            }
        Column {
            sheet.text?.let { message ->
                val words = Studio.lexicon
                Text(words.text(LexKeys.HINT_TITLE), style = Studio.type.header)
                Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Text(
                    words.text(LexKeys.HINT_REMAINING, "count" to sheet.remaining.toString()),
                    style = Studio.type.label,
                )
            }
            card.Surface(visible, host)
        }
    }
}

private const val NO_HINTS = 0
