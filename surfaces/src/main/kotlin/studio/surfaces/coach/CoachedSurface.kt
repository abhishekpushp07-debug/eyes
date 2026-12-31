package studio.surfaces.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.engine.query.argumentView
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.script.model.ir.Target
import studio.surfaces.compare.label
import studio.surfaces.paper.paperForms
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/**
 * Install once with the playback's registry. The hint layer has no target or region access, and it takes no touch.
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
        val ask = request.interaction.index
        val shown = coach.shownHint(kind, ask, gesture) { owner.intent(Intent.CoachSeen(playback, ask, kind)) }
        Box(Modifier.fillMaxSize().firstTouch(shown)) {
            surface.Surface(request, host)
            shows(shown.hint, Studio.lexicon.text(gesture.caption))
        }
    }
}

@Composable
private fun GestureCoach<String>.shownHint(
    page: String,
    question: Int,
    gesture: Gesture,
    seen: () -> Unit,
): ShownHint {
    val still = Studio.reduceMotion
    val words = Studio.lexicon.text(gesture.caption)
    val stays = if (still) LocalAccessibilityManager.current.reading() else MOVE_MS
    val shown = remember(question, still) { ShownHint(seen) }
    DisposableEffect(shown) { onDispose { if (shown.hint != null && shown.untold) takeBack(page) else shown.tell() } }
    LaunchedEffect(shown) {
        shown.come(open(page, gesture, enabled = true, reduceMotion = still, caption = words))
        delay(stays)
        shown.goes()
    }
    return shown
}

/**
 * The same on a page that knows by itself when he has done it, so it counts as seen as soon as it stands there. Draw it last in a Box as
 * large as the page; the words stand at its head.
 */
@Composable
internal fun BoxScope.showOnce(
    coach: GestureCoach<String>,
    page: String,
    question: Int,
    gesture: Gesture,
    seen: () -> Unit,
) {
    val shown = coach.shownHint(page, question, gesture, seen)
    LaunchedEffect(shown.hint) { if (shown.hint != null) shown.tell() }
    shows(shown.hint, Studio.lexicon.text(gesture.caption), Alignment.TopCenter)
}

/**
 * It has been seen when his finger has come or when it has stood its time, but not when the tool closes before. A tool
 * hands in what he saw, and an answer to an older phone is refused. So the phone is told only when his finger has gone
 * and the tool has had its turn, or his very first touch would be lost.
 */
@Stable
private class ShownHint(
    private val seen: () -> Unit,
) {
    var hint: CoachHint? by mutableStateOf(null)
        private set
    var untold = false
        private set
    private var touched = false
    private var down = false

    /** A finger can be faster than the words. They do not come after it. */
    fun come(next: CoachHint?) {
        untold = next != null
        if (touched) goes() else hint = next
    }

    fun goes() {
        hint = null
        if (!down) tell()
    }

    fun press() {
        touched = true
        down = true
        goes()
    }

    fun lift() {
        down = false
        tell()
    }

    fun tell() {
        if (untold) seen()
        untold = false
    }
}

/** Whoever touches the tool needs no hint any more. The finger is only watched: it reaches the tool as ever. */
private fun Modifier.firstTouch(shown: ShownHint): Modifier =
    pointerInput(shown) {
        awaitPointerEventScope {
            awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            shown.press()
            do {
                val fingers = awaitPointerEvent(PointerEventPass.Final).changes
            } while (fingers.any { it.pressed })
            shown.lift()
        }
    }

/**
 * The movement, or the words in its place: at the foot, so the question above stays free. A reader is told the words in
 * both cases, for a finger that moves says nothing. Their place is always there, or he would not notice that they come.
 */
@Composable
private fun BoxScope.shows(
    hint: CoachHint?,
    words: String,
    place: Alignment = Alignment.BottomCenter,
) {
    val high = Studio.colors.onSurfaceHigh
    val dimens = Studio.dimens
    if (hint is CoachHint.Demo) showGestureCoach(hint, high, Studio.type.label)
    val told = Modifier.liveRegion(polite = true).semantics { if (hint is CoachHint.Demo) contentDescription = words }
    val card = Modifier.background(Studio.colors.surface2, Studio.shapes.card).padding(dimens.space12)
    val written = hint is CoachHint.Caption
    BasicText(
        if (written) words else "",
        Modifier
            .align(place)
            .then(if (written) Modifier.padding(dimens.space16) else Modifier.width(REGION_DP.dp))
            .then(told)
            .then(if (written) card else Modifier),
        Studio.type.label.copy(high),
    )
}

/** Somebody who has told his phone that he needs more time to read gets it here too. */
private fun AccessibilityManager?.reading(): Long =
    this?.calculateRecommendedTimeoutMillis(READ_MS, containsText = true) ?: READ_MS

private const val REGION_DP = 1
private const val MOVE_MS = 1_200L
private const val READ_MS = 5_000L
