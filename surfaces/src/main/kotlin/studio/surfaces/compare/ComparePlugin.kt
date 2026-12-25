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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.surfaces.answer.answerAction
import studio.surfaces.answer.answerBar
import studio.surfaces.tool.ToolFeedback
import studio.surfaces.withVisibleRows
import studio.ui.kit.Studio
import studio.ui.phone.plugin.PaperSource
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

public class ComparePlugin private constructor(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
    private val feedback: ComparisonFeedback,
    private val papers: PaperSource?,
    private val image: @Composable (String) -> ImageBitmap?,
) : SurfacePlugin {
    public constructor(
        session: TitleSession,
        fallback: SurfacePlugin,
        image: @Composable (String) -> ImageBitmap? = { null },
    ) : this(session, fallback, ComparisonFeedback(session), null, image)

    public constructor(
        session: TitleSession,
        fallback: SurfacePlugin,
        choices: ToolFeedback,
        image: @Composable (String) -> ImageBitmap?,
    ) : this(session, fallback, choices.comparison, null, image)

    public constructor(
        session: TitleSession,
        fallback: SurfacePlugin,
        choices: ToolFeedback,
        papers: PaperSource,
        image: @Composable (String) -> ImageBitmap?,
    ) : this(session, fallback, choices.comparison, papers, image)

    override val kind: String = "compare"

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
        val key = state.comparisonKey(request.interaction.index, view)
        if (view.fields.label("form") == "pick") {
            pickComparisonFile(request, host, state, view, key)
            return
        }
        if (view.fields.label("form") != "overlay") {
            fallback.Surface(request, host)
            return
        }
        val flags = LocalContext.current.applicationInfo.flags
        val debug = flags and ApplicationInfo.FLAG_DEBUGGABLE != ZERO
        val mode = presentation(view.placeholders, view.development, debug)
        val first = picture(view, "earlier", mode)
        val last = picture(view, "later", mode)
        if (first == null || last == null) {
            missingImage(request, host, debug, state)
            return
        }
        val fresh = remember(key, first, last) { ComparisonFrame(view, first, last) }
        val frame = rememberSaveable(fresh, saver = fresh.spotSaver(key)) { fresh }
        comparison(state, feedback, frame) {
            if (session.state.value === state) host.submit(it)
        }
    }

    @Composable
    private fun pickComparisonFile(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
        state: SessionState,
        view: ArgumentView,
        key: String,
    ) {
        val words = Studio.lexicon
        val fresh =
            remember(key, state.view, papers, words) {
                view.selection(session.argumentFiles(state), papers, words)
            }
        val picker = rememberSaveable(fresh, saver = fresh.pickSaver(key)) { fresh }
        if (picker.left == null) {
            fallback.Surface(request, host)
        } else {
            comparisonPicker(picker, request.interaction.prompt, image) { target ->
                if (session.state.value === state) host.submit(target)
            }
        }
    }

    @Composable
    private fun missingImage(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
        debug: Boolean,
        frame: SessionState,
    ) {
        val rows = remember(session, debug) { ComparisonFeedback.unavailableArt(session, debug) }
        if (rows == null || request.interaction.options.isNotEmpty() || rows.options(frame).isEmpty()) {
            fallback.Surface(request, host)
            return
        }
        val card = remember(rows, fallback) { fallback.withVisibleRows(session, rows::options) }
        val answers = remember(rows, host, frame) { rows.forMissingArt(frame, host) }
        card.Surface(request, answers)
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
                    val tapped = name == view.fields.label("tapOn")
                    reviewImage(name, mode.reviewOutlines(tapped) { art.places() })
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
    frame: ComparisonFrame,
    submit: (Target) -> Unit,
) {
    val entries = feedback.options(publication)
    val colors = Studio.colors
    val lex = Studio.lexicon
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
            val key = if (frame.showList) LexKeys.CHAT_BACK else LexKeys.DECISION_SHOW_OPTIONS
            answerAction(lex.text(key), body) { frame.showList = !frame.showList }
        }
        if (frame.showList) {
            for (row in entries) {
                if (!row.tried) answerAction(row.label, body) { feedback.confirm(publication, row, submit) }
            }
            return@Column
        }
        frame.pictures(body)
        frame.narration?.let { BasicText(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body) }
        frame.ring.value?.let { point ->
            answerBar(lex.text(LexKeys.COMPARE_CONFIRM), lex.text(LexKeys.DECISION_CONFIRM), body) {
                frame.confirm(point, { feedback.record(publication) }, submit)
            }
        }
        if (frame.miss > ZERO) {
            BasicText(publication.toolMissLine ?: lex.text(LexKeys.TOOL_MISS_DEFAULT), style = body)
            LaunchedEffect(frame, frame.miss) {
                delay(MISS_MS)
                frame.miss = ZERO
            }
        }
    }
}

/** Read-only view for an already revealed pair, sharing the divider and gestures of a live prompt. */
@Composable
public fun comparePictures(
    description: String,
    modifier: Modifier = Modifier,
    pictures: () -> Pair<ImageBitmap, ImageBitmap>,
) {
    val (earlier, later) = remember(pictures) { pictures() }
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
    images.zoomableComparison(labels, style, {}, modifier)
}

@Composable
internal fun CompareImages.zoomableComparison(
    labels: CompareLabels,
    style: TextStyle,
    tap: (ImagePoint) -> Unit,
    frame: Modifier,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val gestures =
        rememberTransformableState { centroid, zoom, pan, _ ->
            if (size.width > ZERO && size.height > ZERO) {
                val center =
                    if (centroid.isSpecified) {
                        ImagePoint(centroid.x / size.width - CENTER, centroid.y / size.height - CENTER)
                    } else {
                        ImagePoint(ZERO_F, ZERO_F)
                    }
                transform.value = transform.value.change(zoom, pan.x / size.width, pan.y / size.height, center)
            }
        }
    compareSurface(labels, style, tap, frame.onSizeChanged { size = it }.transformable(gestures))
}

internal fun SharedTransform.change(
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
