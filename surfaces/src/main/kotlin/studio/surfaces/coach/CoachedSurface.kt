package studio.surfaces.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.engine.query.argumentView
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.script.model.ir.Target
import studio.surfaces.compare.label
import studio.surfaces.paper.paperForms
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/**
 * Install once with the playback's registry. The hint layer has no input, target or region access.
 * A tool without a [gesture] stays as it is.
 */
public fun SurfacePlugin.coached(
    owner: TitleSession,
    enabled: Boolean = true,
    gesture: Gesture? = firstGestures[kind],
): SurfacePlugin = if (enabled && gesture != null) CoachedSurface(this, owner, gesture) else this

private class CoachedSurface(
    private val surface: SurfacePlugin,
    private val owner: TitleSession,
    private val gesture: Gesture,
) : SurfacePlugin {
    private val playback = owner.state.value.playback
    private val coach =
        GestureCoach(
            owner.state.value.viewState.coached
                .toSet(),
        )
    override val kind: String get() = surface.kind

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val current = owner.state.value
        if (current.playback != playback || request.interaction != current.interaction) return
        val form = remember(current, request) { current.argumentView(request.interaction)?.fields?.label("form") }
        // A paper tool says on its own table what the hands can do. The finger that pulls a divider would show it wrongly.
        if (kind == "compare" && form in paperForms) return surface.Surface(request, host)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            surface.Surface(request, host)
            val ask = request.interaction.index
            coach.showOnce(kind, ask, gesture) { owner.intent(Intent.CoachSeen(playback, ask, kind)) }
        }
    }
}

/**
 * The first time, a finger shows on [page] what the player's own can do there, or words say it when nothing should move. Draw it last in
 * a Box as large as the page. It has no input, so his touch goes through it. [seen] is told as soon as it stands there.
 */
@Composable
internal fun GestureCoach<String>.showOnce(
    page: String,
    ask: Int,
    gesture: Gesture,
    seen: () -> Unit,
) {
    val still = Studio.reduceMotion
    val caption = Studio.lexicon.text(gesture.caption)
    var showing by remember(ask) { mutableStateOf<CoachHint?>(null) }
    LaunchedEffect(ask, still) {
        val hint = open(page, gesture, enabled = true, reduceMotion = still, caption = caption)
        showing = hint
        if (hint != null) {
            seen()
            delay(if (hint is CoachHint.Caption) READING_MS else SHOWING_MS)
            showing = null
        }
    }
    when (val hint = showing ?: return) {
        is CoachHint.Demo -> {
            if (!still) showGestureCoach(hint, Studio.colors.onSurfaceHigh, Studio.type.label)
        }

        is CoachHint.Caption -> {
            val colors = Studio.colors
            BasicText(
                hint.text,
                Modifier.background(colors.surface2).padding(PAD.dp),
                Studio.type.label.copy(color = colors.onSurfaceHigh, textAlign = TextAlign.Center),
            )
        }
    }
}

private const val PAD = 12
private const val SHOWING_MS = 1_200L

/** Words take longer than a finger. */
private const val READING_MS = 3_000L
