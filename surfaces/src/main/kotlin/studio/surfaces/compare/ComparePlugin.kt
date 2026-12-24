package studio.surfaces.compare

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.ArgumentView
import studio.engine.query.argumentView
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

public class ComparePlugin(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
    private val image: @Composable (String) -> ImageBitmap? = { null },
) : SurfacePlugin {
    override val kind: String = "compare"

    @Composable
    override fun Surface(request: SurfaceRequest, host: SurfaceHost<Target>) {
        val state by session.state.collectAsState()
        val view = remember(state, request) { state.argumentView(request.interaction) }
        if (view == null || view.fields.label("form") != "overlay") {
            fallback.Surface(request, host)
            return
        }
        val flags = LocalContext.current.applicationInfo.flags
        val mode = presentation(view.placeholders, view.development, flags and ApplicationInfo.FLAG_DEBUGGABLE != ZERO)
        val first = picture(view, "earlier", mode)
        val last = picture(view, "later", mode)
        if (first == null || last == null) {
            fallback.Surface(request, host)
            return
        }
        comparison(request.interaction.prompt, view, first, last) {
            if (session.state.value === state) host.submit(it)
        }
    }

    @Composable
    private fun picture(view: ArgumentView, side: String, mode: ComparePlaceholder): ImageBitmap? {
        val name = view.fields.label(side)
        val art = view.images[name] ?: return null
        return when (mode) {
            ComparePlaceholder.IMAGES -> image(name)
            ComparePlaceholder.OPTIONS -> null
            ComparePlaceholder.REVIEW -> remember(art, name, view.fields) {
                reviewImage(name, art, name == view.fields.label("tapOn"))
            }
        }
    }
}

internal fun JsonObject.label(key: String): String = (this[key] as? JsonPrimitive)?.content.orEmpty()

@Composable
private fun comparison(
    prompt: String,
    view: ArgumentView,
    first: ImageBitmap,
    last: ImageBitmap,
    submit: (Target) -> Unit,
) {
    val tapped = view.fields.label("tapOn")
    val spots = remember(view) { view.images[tapped]?.places().orEmpty() }
    val ring = remember(view) { mutableStateOf<ImagePoint?>(null) }
    val pose = remember(view) { mutableStateOf(SharedTransform(ONE, ImagePoint(ZERO_F, ZERO_F))) }
    var miss by remember(view) { mutableStateOf(false) }
    val colors = Studio.colors
    val lex = Studio.lexicon
    val earlier = view.images[view.fields.label("earlier")]
    val later = view.images[view.fields.label("later")]
    val left = earlier?.label("taken").orEmpty()
    val right = later?.label("taken").orEmpty()
    val labels = CompareLabels("$left · $right", lex.text(LexKeys.CHAT_EARLIER), left, "$left · $right")
    val body = Studio.type.body.copy(color = colors.onSurfaceHigh)
    Column(
        Modifier.fillMaxSize().background(colors.surface0).padding(INSET.dp),
        verticalArrangement = Arrangement.spacedBy(SPACE.dp),
    ) {
        BasicText(prompt, style = Studio.type.header.copy(color = colors.onSurfaceHigh))
        val frame = Modifier.zoom { factor, dx, dy, center -> pose.value = pose.value.change(factor, dx, dy, center) }.semantics {
            customActions = spots.map { place ->
                CustomAccessibilityAction(place.label) {
                    ring.value = place.center
                    true
                }
            }
        }
        compareSurface(CompareImages(first, last, pose, ring), labels, body, { ring.value = pose.value.image(it) }, frame)
        BasicText(labels.divider, style = body)
        ring.value?.let { point ->
            BasicText(
                lex.text(LexKeys.DECISION_CONFIRM),
                Modifier.heightIn(min = TOUCH.dp).clickable(role = Role.Button) {
                    if (ring.value !== point) return@clickable
                    ring.value = null
                    val spot = spots.firstOrNull { it.contains(point) }
                    if (spot == null) miss = true else submit(Target.Hotspot(AssetId(tapped), spot.id))
                },
                body,
            )
        }
        if (miss) {
            BasicText(lex.text(LexKeys.TOOL_MISS_DEFAULT), style = body)
            LaunchedEffect(Unit) {
                delay(MISS_MS)
                miss = false
            }
        }
    }
}

@Composable
private fun Modifier.zoom(change: (Float, Float, Float, ImagePoint) -> Unit): Modifier {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val transform = rememberTransformableState { centroid, zoom, pan, _ ->
        if (size.width > ZERO && size.height > ZERO) {
            val center =
                if (centroid.isSpecified) {
                    ImagePoint(centroid.x / size.width - CENTER, centroid.y / size.height - CENTER)
                } else {
                    ImagePoint(ZERO_F, ZERO_F)
                }
            change(zoom, pan.x / size.width, pan.y / size.height, center)
        }
    }
    return onSizeChanged { size = it }.transformable(transform)
}

private fun SharedTransform.change(zoom: Float, dx: Float, dy: Float, center: ImagePoint): SharedTransform {
    val next = (scale * zoom).coerceIn(ONE, MAX_ZOOM)
    val limit = (next - ONE) / HALF
    val x = (center.x + (pan.x - center.x) * next / scale + dx).coerceIn(-limit, limit)
    val y = (center.y + (pan.y - center.y) * next / scale + dy).coerceIn(-limit, limit)
    return SharedTransform(next, ImagePoint(x, y))
}

private const val INSET = 16
private const val SPACE = 12
private const val TOUCH = 48
private const val ZERO = 0
private const val ZERO_F = 0f
private const val ONE = 1f
private const val HALF = 2f
private const val MAX_ZOOM = 4f
private const val MISS_MS = 2_000L

private const val CENTER = 0.5f
