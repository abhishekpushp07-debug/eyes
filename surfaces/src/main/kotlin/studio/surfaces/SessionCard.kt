package studio.surfaces

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

public fun sessionCard(
    owner: TitleSession,
    keywords: Set<String>,
): SurfacePlugin = SessionCard(owner, keywords.toSet())

private class SessionCard(
    private val owner: TitleSession,
    private val keywords: Set<String>,
) : SurfacePlugin {
    override val kind: String = "card"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by owner.state.collectAsState()
        val prompt = request.interaction
        if (frame.interaction != prompt || frame.director.locked || frame.director.gate != null) return
        val info = remember(frame.view, prompt) { frame.decisionInfo(prompt) }
        val remaining = info?.remaining ?: 0
        val card =
            remember(info, request, owner, keywords) {
                val hint: ((SurfaceRequest) -> Unit)? =
                    if (remaining > 0) {
                        { shown ->
                            val current = owner.state.value
                            if (shown == request && current.interaction == prompt) {
                                owner.playFrom(current, Input.Hint(prompt.index)) { _, _ -> }
                            }
                        }
                    } else {
                        null
                    }
                cardSurface(keywords, heavy = { info?.heavy == true }, hint = hint)
            }
        Column {
            info?.revealed?.let { message ->
                val words = Studio.lexicon
                Text(words.text(LexKeys.HINT_TITLE), style = Studio.type.header)
                Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Text(words.text(LexKeys.HINT_REMAINING, "count" to remaining.toString()), style = Studio.type.label)
            }
            card.Surface(request, host)
        }
    }
}
