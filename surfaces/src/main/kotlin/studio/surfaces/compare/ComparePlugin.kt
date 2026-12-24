package studio.surfaces.compare

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.ArgumentView
import studio.engine.query.ComparisonFeedback
import studio.engine.query.argumentFiles
import studio.engine.query.argumentView
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.surfaces.CompareDescriptions
import studio.surfaces.answer.answerAction
import studio.surfaces.answer.answerBar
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
    private val feedback = ComparisonFeedback(session)

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val state by session.state.collectAsState()
        val view = remember(state, request) { state.argumentView(request.interaction) }
        if (view == null) {
            fallback.Surface(request, host)
            return
        }
        if (view.fields.label("form") == "pick") {
            val picker = remember(state, view) { view.selection(session.argumentFiles(state)) }
            if (picker.left == null) {
                fallback.Surface(request, host)
            } else {
                comparisonPicker(picker, request.interaction.prompt, image) { target ->
                    if (session.state.value === state) host.submit(target)
                }
            }
            return
        }
        if (view.fields.label("form") != "overlay") {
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
        comparison(state, feedback, view, first, last) {
            if (session.state.value === state) host.submit(it)
        }
    }

    @Composable
    private fun picture(
        view: ArgumentView,
        side: String,
        mode: ComparePlaceholder,
    ): ImageBitmap? {
        val name = view.fields.label(side)
        val art = view.images[name] ?: return null
        return when (mode) {
            ComparePlaceholder.IMAGES -> {
                image(name)
            }

            ComparePlaceholder.OPTIONS -> {
                null
            }

            ComparePlaceholder.REVIEW -> {
                remember(art, name, view.fields) {
                    reviewImage(name, art, name == view.fields.label("tapOn"))
                }
            }
        }
    }
}

internal fun JsonObject.label(key: String): String = (this[key] as? JsonPrimitive)?.content.orEmpty()

@Composable
private fun comparison(
    publication: SessionState,
    feedback: ComparisonFeedback,
    view: ArgumentView,
    first: ImageBitmap,
    last: ImageBitmap,
    submit: (Target) -> Unit,
) {
    val tapped = view.fields.label("tapOn")
    val spots = remember(view) { view.images[tapped]?.places().orEmpty() }
    val ring = remember(view) { mutableStateOf<ImagePoint?>(null) }
    val pose = remember(view) { mutableStateOf(SharedTransform(ONE, ImagePoint(ZERO_F, ZERO_F))) }
    var miss by remember(view) { mutableIntStateOf(ZERO) }
    var showList by remember(view) { mutableStateOf(false) }
    val entries = remember(publication, miss) { feedback.options(publication) }
    var narration by remember(view) { mutableStateOf<String?>(null) }
    var choseElsewhere by remember(view) { mutableStateOf(false) }
    val colors = Studio.colors
    val lex = Studio.lexicon
    val earlier = view.images[view.fields.label("earlier")]
    val later = view.images[view.fields.label("later")]
    val left = earlier?.label("taken").orEmpty().ifBlank { lex.text(LexKeys.COMPARE_EARLIER) }
    val right = later?.label("taken").orEmpty().ifBlank { lex.text(LexKeys.COMPARE_LATER) }
    val labels =
        CompareLabels(lex.text(LexKeys.COMPARE_DIVIDER), lex.text(LexKeys.COMPARE_HOLD), left, "$left · $right")
    val elsewhere = lex.text(LexKeys.COMPARE_ELSEWHERE)
    val descriptions =
        CompareDescriptions(
            earlier?.label("alt").orEmpty().ifBlank { left },
            later?.label("alt").orEmpty().ifBlank { right },
            spots.map { it to it.label },
            elsewhere,
        ) { place ->
            choseElsewhere = place == null
            ring.value = place?.center ?: ImagePoint(ZERO_F, ZERO_F)
        }
    val describeEarlier = lex.text(LexKeys.COMPARE_DESCRIBE_EARLIER)
    val describeLater = lex.text(LexKeys.COMPARE_DESCRIBE_LATER)
    val body = Studio.type.body.copy(color = colors.onSurfaceHigh)
    Column(
        Modifier.fillMaxSize().background(colors.surface0).padding(INSET.dp),
        verticalArrangement = Arrangement.spacedBy(SPACE.dp),
    ) {
        BasicText(
            publication.interaction?.prompt.orEmpty(),
            style = Studio.type.header.copy(color = colors.onSurfaceHigh),
        )
        if (entries.isNotEmpty()) {
            val key = if (showList) LexKeys.CHAT_BACK else LexKeys.DECISION_SHOW_OPTIONS
            answerAction(lex.text(key), body) { showList = !showList }
        }
        if (showList) {
            for (row in entries) {
                if (!row.tried) answerAction(row.label, body) { feedback.confirm(publication, row, submit) }
            }
            return@Column
        }
        val frame =
            Modifier
                .zoom {
                    factor,
                    dx,
                    dy,
                    center,
                    ->
                    pose.value = pose.value.change(factor, dx, dy, center)
                }.semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(describeEarlier) {
                            narration = descriptions.earlier
                            true
                        },
                        CustomAccessibilityAction(describeLater) {
                            narration = descriptions.later
                            true
                        },
                    ) +
                        descriptions.choices.map { action ->
                            CustomAccessibilityAction(action.label) {
                                action.activate()
                                true
                            }
                        }
                }
        compareSurface(CompareImages(first, last, pose, ring), labels, body, {
            choseElsewhere = false
            ring.value = pose.value.image(it)
        }, frame)
        BasicText(labels.showingBoth, style = body)
        narration?.let { BasicText(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body) }
        ring.value?.let { point ->
            answerBar(lex.text(LexKeys.COMPARE_CONFIRM), lex.text(LexKeys.DECISION_CONFIRM), body) {
                if (ring.value !== point) return@answerBar
                val spot = if (choseElsewhere) null else spots.firstOrNull { it.contains(point) }
                ring.value = null
                if (spot ==
                    null
                ) {
                    miss = feedback.record(publication)
                } else {
                    submit(Target.Hotspot(AssetId(tapped), spot.id))
                }
            }
        }
        if (miss > ZERO) {
            BasicText(lex.text(LexKeys.TOOL_MISS_DEFAULT), style = body)
            LaunchedEffect(miss) {
                delay(MISS_MS)
                miss = ZERO
            }
        }
    }
}

/** Read-only view for an already revealed pair, sharing the divider and gestures of a live prompt. */
@Composable
public fun comparePictures(
    earlier: ImageBitmap,
    later: ImageBitmap,
    description: String,
    modifier: Modifier = Modifier,
) {
    val lex = Studio.lexicon
    val labels =
        CompareLabels(
            lex.text(LexKeys.COMPARE_DIVIDER),
            lex.text(LexKeys.COMPARE_HOLD),
            lex.text(LexKeys.COMPARE_EARLIER),
            description,
        )
    val pose = remember(earlier, later) { mutableStateOf(SharedTransform(ONE, ImagePoint(ZERO_F, ZERO_F))) }
    val images = remember(pose) { CompareImages(earlier, later, pose, mutableStateOf(null)) }
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val frame = modifier.zoom { factor, dx, dy, center -> pose.value = pose.value.change(factor, dx, dy, center) }
    compareSurface(images, labels, style, {}, frame)
}

@Composable
private fun Modifier.zoom(change: (Float, Float, Float, ImagePoint) -> Unit): Modifier {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val transform =
        rememberTransformableState { centroid, zoom, pan, _ ->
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

private fun SharedTransform.change(
    zoom: Float,
    dx: Float,
    dy: Float,
    center: ImagePoint,
): SharedTransform {
    val next = (scale * zoom).coerceIn(ONE, MAX_ZOOM)
    val limit = (next - ONE) / HALF
    val x = (center.x + (pan.x - center.x) * next / scale + dx).coerceIn(-limit, limit)
    val y = (center.y + (pan.y - center.y) * next / scale + dy).coerceIn(-limit, limit)
    return SharedTransform(next, ImagePoint(x, y))
}

private const val INSET = 16
private const val SPACE = 12
private const val ZERO = 0
private const val ZERO_F = 0f
private const val ONE = 1f
private const val HALF = 2f
private const val MAX_ZOOM = 4f
private const val MISS_MS = 2_000L

private const val CENTER = 0.5f
