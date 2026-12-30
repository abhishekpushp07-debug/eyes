package studio.surfaces

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.PersistentList
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.query.decisionInfo
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.surfaces.card.HintSheet
import studio.surfaces.card.outcomeOrigin
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.ToolChoices
import studio.ui.phone.shell.rememberAsked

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
        key(prompt) {
            // A question of its own steps aside while the story speaks. The list of a tool stays, as every tool does.
            val holds = prompt.present == Presentation.TOOL
            val heard = if (holds) owner.rememberAsked(frame) { it.hears(prompt) } else frame.hears(prompt)
            if (heard != null) card(heard, request, host)
        }
    }

    /** The question as the story stood when it listened, with the rows of last resort. */
    private class Heard(
        val frame: SessionState,
        val extra: PersistentList<OptionView>?,
    )

    private fun SessionState.hears(prompt: InteractionView): Heard? {
        if (outcomeOrigin(prompt) == null) return null
        return Heard(this, if (prompt.options.isEmpty()) options?.invoke(this) else null)
    }

    @Composable
    private fun card(
        heard: Heard,
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame = heard.frame
        val extra = heard.extra
        val prompt = request.interaction
        val origin = frame.outcomeOrigin(prompt)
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
