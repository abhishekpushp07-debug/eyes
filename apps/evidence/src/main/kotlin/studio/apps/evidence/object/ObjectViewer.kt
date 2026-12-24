package studio.apps.evidence.objectviewer

import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import studio.apps.evidence.board.LocalBoardClue
import studio.render.scene3d.api.Availability
import studio.render.scene3d.host.SceneSurface
import studio.render.scene3d.host.viewerGestures
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.plugin.evidenceViewer

private const val OPAQUE = 1f
private const val TRANSPARENT = 0f
private const val OFF = 0
private const val OPEN_3D = "View in 3D"
private const val OPEN_PHOTOS = "Stills"

/** Pin detail slot. Policy chooses the renderer once, when the player opens the pin. */
@Composable
public fun ObjectViewer(
    currentPin: () -> ObjectPin,
    enabled: Boolean = LocalObjects3dEnabled.current,
    eligibleTier: Boolean = LocalDeviceTier.current != DeviceTier.LOW,
    allowance: Int = LocalObjectAllowance.current,
) {
    val pin = currentPin()
    val first = pin.stills.firstOrNull() ?: return
    var origin by remember(pin) { mutableStateOf(Rect.Zero) }
    val clue = LocalBoardClue.current
    val entry = remember(pin, clue) { ObjectEntry(pin, clue) }
    DisposableEffect(entry) { onDispose(entry::dispose) }
    val availability by pin.scene.availability.collectAsState()
    val use3d = enabled && eligibleTier && allowance > OFF && availability !is Availability.Unavailable
    SideEffect(entry) { entry.restore(use3d, allowance) }
    Thumbnail(first, use3d) { bounds ->
        if (entry.opening == null) {
            origin = bounds
            entry.open(use3d, allowance)
        }
    }
    entry.opening?.let { opening ->
        val publication =
            pin.session
                ?.state
                ?.collectAsState()
                ?.value
        val state = opening.state
        SideEffect(opening, publication, state.phase, state.answer, opening.photos.index) {
            entry.bind(opening, publication)
        }
        val dismiss = remember(opening) { { entry.dismiss(opening, SystemClock.uptimeMillis()) } }
        OpenObject(opening, allowance, origin, dismiss, entry::closed)
    }
}

@Composable
private fun Thumbnail(
    first: ObjectStill,
    use3d: Boolean,
    open: (Rect) -> Unit,
) {
    var thumbnail by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            first.image,
            first.metadata.alt,
            Modifier.size(Studio.dimens.minTouchTarget).onPlaced { thumbnail = it },
        )
        SecondaryButton(if (use3d) OPEN_3D else OPEN_PHOTOS, {
            open(thumbnail?.takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero)
        })
    }
}

@Composable
private fun OpenObject(
    opening: ObjectSession,
    allowance: Int,
    origin: Rect,
    dismiss: () -> Unit,
    close: () -> Unit,
) {
    evidenceViewer()
    val state = opening.state
    val reduce = Studio.reduceMotion || usingScreenReader()
    val opacity = remember(opening) { mutableFloatStateOf(OPAQUE) }
    val expanding = remember(opening, reduce) { Animatable(if (reduce) OPAQUE else TRANSPARENT) }
    val motion = Studio.motion
    val closed = state.phase == ViewerPhase.CLOSED
    LaunchedEffect(closed, expanding) {
        if (!reduce) expanding.animateTo(if (closed) TRANSPARENT else OPAQUE, motion.appOpen.spec)
        if (closed) close()
    }
    val viewer = opening.visibleViewer
    if (viewer != null) {
        SideEffect(viewer, allowance, reduce) {
            viewer.allowance(allowance)
            viewer.reduceMotion(reduce)
        }
        LaunchedEffect(viewer) {
            viewer.state.collect { opening.update(it, SystemClock.uptimeMillis()) }
        }
    }
    LaunchedEffect(state.phase) {
        opacity.floatValue = state.stillAlpha(SystemClock.uptimeMillis())
        state.fade { opacity.floatValue = it }
    }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        ObjectPage({ opening }, dismiss, { opacity.floatValue }, Expansion(origin) { expanding.value }) {
            if (viewer != null) {
                SceneSurface({ viewer }, Modifier.fillMaxSize().viewerGestures(viewer, reduce, opening.pickForQuestion))
            }
        }
    }
}

private suspend fun ObjectViewerState<*, *, *>.fade(draw: (Float) -> Unit) {
    while (phase == ViewerPhase.SHOWING || phase == ViewerPhase.CLOSING) {
        val alpha =
            withFrameMillis { now ->
                val value = stillAlpha(now)
                draw(value)
                finishTransition(now)
                value
            }
        if (alpha == TRANSPARENT && phase == ViewerPhase.SHOWING) return
    }
}

internal data class Expansion(
    val source: Rect = Rect.Zero,
    val progress: () -> Float = { OPAQUE },
)

@Composable
internal fun ObjectPage(
    session: () -> ObjectSession,
    dismiss: () -> Unit,
    opacity: () -> Float,
    expansion: Expansion = Expansion(),
    frame: @Composable () -> Unit,
) {
    val opening = session()
    val size = Studio.dimens
    val layout =
        Modifier
            .fillMaxSize()
            .background(Studio.colors.surface0)
            .safeDrawingPadding()
            .padding(size.space16)
    Column(layout, verticalArrangement = Arrangement.spacedBy(size.space12)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(opening.pin.title, Modifier.weight(OPAQUE), Studio.type.header)
            QuietButton("Close", dismiss)
        }
        Box(Modifier.fillMaxWidth().weight(OPAQUE), contentAlignment = Alignment.Center) {
            ObjectFrame(opening, opacity, expansion, frame)
        }
        ViewerActions(opening)
    }
}

@Composable
private fun ObjectFrame(
    opening: ObjectSession,
    opacity: () -> Float,
    expansion: Expansion,
    frame: @Composable () -> Unit,
) {
    val state = opening.state
    val image =
        opening.pin.stills
            .first()
            .image
    val bounds = remember { mutableStateOf(Rect.Zero) }
    val layout =
        Modifier
            .aspectRatio(image.width.toFloat() / image.height)
            .onPlaced { bounds.value = it.boundsInWindow() }
            .expandFrom(expansion.source, { bounds.value }, expansion.progress)
            .clip(Studio.shapes.card)
            .background(Studio.colors.surface1)
            .cameraActions(opening.options)
    Box(layout) {
        if (state.phase == ViewerPhase.STILLS) {
            Stills { opening.photos }
        } else {
            frame()
            Image(image, null, Modifier.fillMaxSize().graphicsLayer { alpha = opacity() })
        }
        if (state.acceptsParts) Box(Modifier.matchParentSize().partActions(opening.options, state))
    }
}

private fun Modifier.expandFrom(
    source: Rect,
    frame: () -> Rect,
    progress: () -> Float,
): Modifier =
    graphicsLayer {
        val target = frame()
        val t = progress().coerceIn(TRANSPARENT, OPAQUE)
        if (!source.isEmpty && !target.isEmpty) {
            val remaining = OPAQUE - t
            val delta = source.center - target.center
            translationX = remaining * delta.x
            translationY = remaining * delta.y
            scaleX = t + remaining * source.width / target.width
            scaleY = t + remaining * source.height / target.height
        }
    }

@Composable
private fun ViewerActions(opening: ObjectSession) {
    val state = opening.state
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        QuietButton("Reset", { opening.move(CameraStep.RESET) })
        if (state.phase != ViewerPhase.STILLS) {
            SecondaryButton(OPEN_PHOTOS, state::showStills)
        } else {
            val count = opening.pin.stills.size
            val index = opening.photos.index.inc()
            QuietButton("$index/$count", { opening.move(CameraStep.RIGHT) })
        }
    }
    val answer = state.answer
    if (answer == null) {
        if (state.hasQuestion) Spacer(Modifier.size(Studio.dimens.minTouchTarget))
        return
    }
    val part = opening.pin.parts[answer] ?: opening.options.labels.elsewhere
    Row(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(part, Modifier.weight(OPAQUE))
        val cancel = state.answerAction(state::dismissAnswer)
        val confirm = state.answerAction(state::confirm)
        AnswerControls({ state.answerVersion }, cancel, confirm)
    }
}

@Composable
private fun usingScreenReader(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var active by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { active = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return active
}
