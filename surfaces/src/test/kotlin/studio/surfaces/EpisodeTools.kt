package studio.surfaces

import android.content.pm.ApplicationInfo
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.robolectric.RuntimeEnvironment
import studio.engine.query.argumentView
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.surfaces.clock.clockSurface
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.compare.places
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest

internal fun ToolSession.chooseClock(
    host: SurfaceHost<Target>,
    label: String,
) {
    val plugin = clockSurface(session, title, pack)
    val request = SurfaceRequest(plugin.kind, checkNotNull(state.interaction))
    spokenScreen({ plugin.Surface(request, host) }) {
        nodes()
        time.advanceUntilIdle()
        repeat(SCROLL_LIMIT) {
            val rows = nodes()
            val choice = rows.singleOrNull { it.clickable && it.label == label }
            if (choice != null) {
                choice.activate()
                return@spokenScreen
            }
            val scroll = rows.firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
            check(scroll?.invoke(HORIZONTAL, SCROLL) == true) { "Missing clock answer" }
            advance(SETTLE_SCROLL)
        }
        error("Clock choice never entered the viewport")
    }
}

/** Decode only the visible buffers. Region labels, coordinates and placeholder flags stay as compiled. */
internal fun ToolSession.ring(
    host: SurfaceHost<Target>,
    region: String,
) {
    val frame = state
    val prompt = checkNotNull(frame.interaction)
    val view = checkNotNull(frame.argumentView(prompt))
    val layer =
        view.fields
            .getValue("tapOn")
            .jsonPrimitive.content
    val place =
        view.images
            .getValue(layer)
            .places()
            .single { it.id == region }
    val plugin = ComparePlugin(session, SpokenTarget()) { remember(it) { ImageBitmap(WIDTH, HEIGHT) } }
    val request = SurfaceRequest(plugin.kind, prompt)
    withReviewBuild {
        spokenScreen({ plugin.Surface(request, host) }) {
            custom(place.label)
            time.advanceUntilIdle()
            check(state.committedInputs == frame.committedInputs)
            pick(Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
        }
    }
}

/** The development pack has stand-in images. Let the installed renderer draw its own review contours. */
internal fun withReviewBuild(content: () -> Unit) {
    val info = RuntimeEnvironment.getApplication().applicationInfo
    val saved = info.flags
    try {
        info.flags = saved or ApplicationInfo.FLAG_DEBUGGABLE
        content()
    } finally {
        info.flags = saved
    }
}

private const val HORIZONTAL = 0f
private const val SCROLL_LIMIT = 20
private const val SCROLL = 420f
private const val SETTLE_SCROLL = 400L
private const val WIDTH = 120
private const val HEIGHT = 90
