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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.engine.query.argumentView
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.surfaces.compare.label
import studio.surfaces.paper.paperForms
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** Install once with the playback's registry. The hint layer has no input, target or region access. */
public fun SurfacePlugin.coached(
    owner: TitleSession,
    enabled: Boolean = true,
): SurfacePlugin {
    val gesture =
        when (kind) {
            "compare" -> Gesture.DIVIDER
            "cross" -> Gesture.CHIP
            "search" -> Gesture.SEARCH
            "clock" -> Gesture.RING
            else -> return this
        }
    return if (enabled) CoachedSurface(this, owner, gesture) else this
}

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
        val still = Studio.reduceMotion
        val caption = Studio.lexicon.text(gesture.caption())
        var showing by remember(request.interaction.index) { mutableStateOf<CoachHint?>(null) }
        LaunchedEffect(request.interaction.index, still) {
            showing = coach.open(kind, gesture, enabled = true, reduceMotion = still, caption = caption)
            if (showing != null) {
                owner.intent(Intent.CoachSeen(playback, request.interaction.index, kind))
                delay(DURATION.toLong())
                showing = null
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            surface.Surface(request, host)
            when (val hint = showing ?: return@Box) {
                is CoachHint.Demo -> {
                    if (!still) showGestureCoach(hint, Studio.colors.onSurfaceHigh, Studio.type.label)
                }

                is CoachHint.Caption -> {
                    val colors = Studio.colors
                    BasicText(
                        hint.text,
                        Modifier.background(colors.surface2).padding(PAD.dp),
                        Studio.type.label.copy(color = colors.onSurfaceHigh),
                        maxLines = SINGLE,
                    )
                }
            }
        }
    }
}

private fun Gesture.caption(): String =
    when (this) {
        Gesture.DIVIDER -> LexKeys.GUIDE_DIVIDER
        Gesture.RING -> LexKeys.GUIDE_RING
        Gesture.CHIP -> LexKeys.GUIDE_CHIP
        Gesture.SEARCH -> LexKeys.GUIDE_SEARCH
    }

private const val SINGLE = 1
private const val PAD = 12
private const val DURATION = 1200
