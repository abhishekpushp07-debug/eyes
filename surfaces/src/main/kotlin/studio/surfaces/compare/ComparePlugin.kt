package studio.surfaces.compare

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.ComparisonFeedback
import studio.engine.query.argumentView
import studio.engine.session.TitleSession
import studio.script.model.ir.Target
import studio.surfaces.tool.ToolFeedback
import studio.ui.phone.plugin.PaperSource
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.rememberToolAnswer

public class ComparePlugin private constructor(
    private val kit: CompareKit,
) : SurfacePlugin {
    public constructor(
        session: TitleSession,
        fallback: SurfacePlugin,
        image: @Composable (String) -> ImageBitmap? = { null },
    ) : this(CompareKit(session, fallback, ComparisonFeedback(session), null, image))

    public constructor(
        session: TitleSession,
        fallback: SurfacePlugin,
        choices: ToolFeedback,
        image: @Composable (String) -> ImageBitmap?,
    ) : this(CompareKit(session, fallback, choices.comparison, null, image))

    public constructor(
        session: TitleSession,
        fallback: SurfacePlugin,
        choices: ToolFeedback,
        papers: PaperSource,
        image: @Composable (String) -> ImageBitmap?,
    ) : this(CompareKit(session, fallback, choices.comparison, papers, image))

    override val kind: String = "compare"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val now by kit.session.state.collectAsState()
        // The phone lies there for an hour, and the story shows no question. His table stays: it stands on the last frame that did.
        val last = remember(request) { mutableStateOf(now) }
        val state = now.takeIf { it.argumentView(request.interaction) != null } ?: last.value
        SideEffect { last.value = state }
        val view = remember(state, request) { state.argumentView(request.interaction) }
        val form = view?.let { compareForms[it.fields.label("form")] }
        if (view == null || form == null) {
            kit.fallback.Surface(request, host)
        } else {
            val give = kit.session.rememberToolAnswer(request.interaction.index, host)
            kit.form(CompareScene(request, host, state, view, give))
        }
    }
}

internal fun JsonObject.label(key: String): String = (this[key] as? JsonPrimitive)?.content.orEmpty()
