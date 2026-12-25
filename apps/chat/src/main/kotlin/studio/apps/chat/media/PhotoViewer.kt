package studio.apps.chat.media

import android.os.Debug
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.PictureMetadata
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.kit.tokens.minimumTouchTarget
import studio.ui.phone.plugin.evidenceViewer

@Immutable
internal data class ViewerDetails(
    val sender: String,
    val time: String,
    val info: String,
    val origin: PhotoBounds? = null,
    val picture: PictureMetadata? = null,
)

internal data class ViewerActions(
    val close: () -> Unit,
    val save: () -> Unit,
    val onRegionTap: ((String) -> Unit)? = null,
    val readInfo: () -> Unit = {},
    val saving: Saving = Saving.OPEN,
)

/** The evidence can take the picture, holds it already, or has no room for one more. */
internal enum class Saving(
    val words: String,
) {
    OPEN(LexKeys.LIVE_MENU_SAVE),
    SAVED(LexKeys.MEDIA_SAVED),
    FULL(LexKeys.EVIDENCE_LIMIT),
}

private const val CHOICES_HEIGHT = 180
private const val OPEN = 1f
private const val CLOSED = 0f
private const val HALF = 0.5f
private const val BAR_ALPHA = 0.65f

@Composable
internal fun photoViewer(
    state: ZoomState,
    details: ViewerDetails,
    actions: ViewerActions,
    showInfo: Boolean = false,
    image: @Composable () -> Unit,
) {
    evidenceViewer()
    // A new window size replaces zoom geometry, not the picture that is opening or closing.
    val info = remember(details) { mutableStateOf(showInfo) }
    val transition = Studio.motion.sendFly
    val origin = details.origin.takeUnless { transition.fade }
    val opening = remember(details) { Animatable(if (origin == null) OPEN else CLOSED) }
    val closing = remember(details) { mutableStateOf(false) }
    val settled = remember(details) { mutableStateOf(false) }
    val close = rememberUpdatedState(actions.close)
    LaunchedEffect(opening, closing.value, transition) {
        val destination = if (closing.value) CLOSED else OPEN
        opening.animateTo(destination, transition.spec)
        if (destination == CLOSED) close.value() else settled.value = true
    }
    key(state) {
        val dismiss = remember(closing) { { closing.value = true } }
        val comparison = rememberComparison(state, details, actions)
        val glide = rememberGlide(state)
        val contact = remember { PhotoContact() }
        val idle = { settled.value && !closing.value && !glide.moving && contact.idle(state) }
        Box(Modifier.fillMaxSize().then(contact.observer)) {
            Box(viewerBackdrop(glide) { opening.value })
            Box(
                viewerImage(details)
                    .photoGestures(state, dismiss, comparison.tap, glide)
                    .graphicsLayer { viewerTransform(state.geometry, glide.layer, origin, opening.value) },
                contentAlignment = Alignment.Center,
            ) { photoAtRest(actions.onRegionTap == null, idle, image) }
            regionOverlay(state, comparison.regions, enabled = info.value && Debug.isDebuggerConnected())
            viewerToolbar(details, dismiss, actions.saving, actions.save) {
                info.value = !info.value
                if (info.value) actions.readInfo()
            }
            val bottom = Modifier.align(Alignment.BottomStart).fillMaxWidth()
            viewerFooter(bottom, if (info.value) details else null, comparison, actions)
        }
    }
}

@Composable
private fun viewerFooter(
    bottom: Modifier,
    info: ViewerDetails?,
    comparison: ViewerComparison,
    actions: ViewerActions,
) {
    if (info != null) {
        val panel = bottom.background(Color.Black).safeBottom().padding(MediaTokens.inset)
        mediaText(info.info, panel, color = Color.White)
    } else {
        val panel = bottom.safeBottom().heightIn(max = CHOICES_HEIGHT.dp)
        regionChoices(comparison.regions, actions.onRegionTap, panel)
    }
}

@Composable
private fun viewerImage(details: ViewerDetails): Modifier =
    Modifier
        .fillMaxSize()
        .photoDescription(details.picture?.alt, details.sender, details.time)

private fun viewerBackdrop(
    glide: ViewerGlide,
    progress: () -> Float,
): Modifier =
    Modifier
        .fillMaxSize()
        .graphicsLayer { alpha = glide.layer.opacity * progress() }
        .background(Color.Black)

@Composable
private fun rememberComparison(
    state: ZoomState,
    details: ViewerDetails,
    actions: ViewerActions,
): ViewerComparison {
    val density = LocalDensity.current.density
    return remember(state, actions, details.picture, density) {
        ViewerComparison(state, details.picture, actions, density)
    }
}

internal class ViewerComparison(
    state: ZoomState,
    picture: PictureMetadata?,
    actions: ViewerActions,
    density: Float,
) {
    val regions = picture?.activeRegions(actions.onRegionTap != null).orEmpty().toPersistentList()
    val tap: (Offset) -> Unit =
        if (actions.onRegionTap == null) {
            {}
        } else {
            regionTapHandler(state, density, regions, actions.onRegionTap)
        }
}

@Composable
internal fun PhotoActions.forPicture(details: ViewerDetails): PhotoActions =
    copy(
        description = MediaA11y.photo(details.picture?.alt, details.sender, details.time, LocalMediaWords.current),
    )

private fun GraphicsLayerScope.viewerTransform(
    geometry: ZoomGeometry,
    layer: ViewerLayer,
    origin: PhotoBounds?,
    progress: Float,
) {
    val fitted = geometry.fitted
    val center = geometry.center
    if (origin == null || fitted.x <= CLOSED || fitted.y <= CLOSED) {
        translationX = layer.offset.x
        translationY = layer.offset.y
        scaleX = layer.scale
        scaleY = layer.scale
        alpha = progress
        return
    }
    val startX = origin.left + origin.width * HALF - center.x
    val startY = origin.top + origin.height * HALF - center.y
    val initialX = origin.width / fitted.x
    val initialY = origin.height / fitted.y
    translationX = startX * (OPEN - progress) + layer.offset.x * progress
    translationY = startY * (OPEN - progress) + layer.offset.y * progress
    scaleX = initialX * (OPEN - progress) + layer.scale * progress
    scaleY = initialY * (OPEN - progress) + layer.scale * progress
    alpha = OPEN
}

@Composable
internal fun viewerToolbar(
    details: ViewerDetails,
    dismiss: () -> Unit,
    saving: Saving,
    save: () -> Unit,
    info: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = BAR_ALPHA)).safeTop()) {
        val words = LocalMediaWords.current
        val byline = words.mediaByline(details.sender, details.time)
        if (byline.isNotBlank()) {
            mediaText(byline, Modifier.padding(MediaTokens.inset), MediaTokens.title, Color.White)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            viewerIcon(Icons.Close, "Close", dismiss)
            Box(Modifier.weight(OPEN), contentAlignment = Alignment.Center) {
                val label = words.text(saving.words, "evidence" to words.text(LexKeys.EVIDENCE_TITLE))
                val touch = Modifier.minimumTouchTarget().mediaAction(saving == Saving.OPEN, action = save)
                mediaText(label, touch.padding(MediaTokens.inset), MediaTokens.detail, Color.White)
            }
            viewerIcon(Icons.Info, "Info", info)
        }
        showInChatControl()
    }
}

@Composable
private fun viewerIcon(
    icon: ImageVector,
    label: String,
    action: () -> Unit,
) {
    val touch = Modifier.minimumTouchTarget().mediaAction(action = action).padding(MediaTokens.inset)
    Icon(icon, label, touch.size(MediaTokens.icon), Color.White)
}

/** Read overlay visibility in this restartable scope, never in the lazy conversation or its row. */
internal class PhotoOverlayState {
    private val bounds = mutableStateOf<PhotoBounds?>(null)
    val origin: PhotoBounds? get() = bounds.value

    fun open(origin: PhotoBounds) {
        bounds.value = origin
    }

    fun close() {
        bounds.value = null
    }
}

@Composable
internal fun photoOverlay(
    overlay: PhotoOverlayState,
    viewer: @Composable (PhotoBounds) -> Unit,
) {
    val origin = overlay.origin
    if (origin != null) viewer(origin)
}

internal fun Lexicon.mediaByline(
    sender: String,
    time: String,
): String =
    when {
        time.isBlank() -> sender
        sender.isBlank() -> time
        else -> text(LexKeys.MEDIA_BY_TIME, "sender" to sender, "time" to time)
    }
