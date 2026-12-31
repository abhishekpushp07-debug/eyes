package studio.surfaces.compare

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.phone.shell.writtenList
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MINIMUM = 0f
private const val MAXIMUM = 1f
private const val STEP = 0.05f
private const val HALF = 0.5f
private const val LINE_DP = 2
private const val HALO_DP = 2
private const val DISTANCE_DP = 24
private const val DIAMETER_DP = 48
private const val HANDLE_DP = 10
private const val HANDLE_Y = 0.14f
private const val SINGLE_TOUCH = 1

/** Images are fixed for the question. Only the observed transform and ring change. */
@Stable
internal class CompareImages(
    val earlier: ImageBitmap,
    val later: ImageBitmap,
    val transform: MutableState<SharedTransform>,
    val ring: State<ImagePoint?>,
)

@Immutable
internal data class CompareLabels(
    val divider: String,
    val holdEarlier: String,
    val showingEarlier: String,
    val showingBoth: String,
)

@Stable
internal class Wipe(
    start: Float = HALF,
    initialHold: Boolean = false,
) {
    private val selection = CompareState()
    var fraction by mutableFloatStateOf(selection.divider)
        private set

    /** The switch of a screen reader. It stays as it was left, also behind a closed screen. */
    private var switched by mutableStateOf(initialHold)

    /** A finger or a key, and only as long as it is down. */
    private var pressed by mutableStateOf(false)
    val held: Boolean get() = switched || pressed

    init {
        set(start)
    }

    fun switch() {
        switched = !held
        pressed = false
    }

    fun press() {
        pressed = true
    }

    fun release() {
        pressed = false
        switched = false
    }

    fun set(value: Float): Boolean {
        selection.move(value)
        val changed = selection.divider != fraction
        fraction = selection.divider
        return changed
    }

    companion object {
        /** A finger that was down is not saved: nobody would lift it again. */
        val Saver =
            writtenList<Wipe>({ listOf(it.fraction, it.switched) }) { kept ->
                val start = kept.firstOrNull() as? Float
                start?.takeIf(Float::isFinite)?.let { Wipe(it, true in kept) }
            }
    }
}

/** Pass the shared zoom gesture modifier on the frame. Only drawing and semantics observe divider motion. */
@Composable
internal fun CompareImages.compareSurface(
    labels: CompareLabels,
    style: TextStyle,
    onTap: (ImagePoint) -> Unit,
    frame: Modifier = Modifier,
    wipe: Wipe = rememberSaveable(earlier, later, saver = Wipe.Saver) { Wipe() },
) {
    val images = this
    val halo = Studio.colors.surface0
    Column {
        Canvas(
            frame
                .testTag("compare_frame")
                .fillMaxWidth()
                .aspectRatio(images.earlier.width.toFloat() / images.earlier.height)
                .pointerInput(onTap) {
                    detectTapGestures { at -> onTap(ImagePoint(at.x / size.width, at.y / size.height)) }
                }.divider(wipe, labels.divider),
        ) {
            drawComparison(images, wipe, style.color, halo)
        }
        holdEarlier(wipe, labels, style)
    }
}

private fun Modifier.divider(
    wipe: Wipe,
    label: String,
): Modifier =
    semantics {
        contentDescription = label
        progressBarRangeInfo = ProgressBarRangeInfo(wipe.fraction, MINIMUM..MAXIMUM)
        setProgress { wipe.set(it) }
    }.onKeyEvent { event -> wipe.onKey(event) }
        .focusable()
        .pointerInput(wipe) {
            awaitEachGesture {
                val touch = awaitFirstDown()
                val handle = size.width * wipe.fraction
                if (abs(touch.position.x - handle) > DISTANCE_DP.dp.toPx()) return@awaitEachGesture
                touch.consume()
                val offset = touch.position.x - handle
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.size != SINGLE_TOUCH) break
                    val change = event.changes.single()
                    if (!change.pressed) break
                    wipe.set((change.position.x - offset) / size.width)
                    change.consume()
                } while (true)
            }
        }

private fun Wipe.onKey(event: KeyEvent): Boolean =
    when {
        event.type != KeyEventType.KeyDown -> false
        event.key == Key.DirectionLeft -> set(fraction - STEP)
        event.key == Key.DirectionRight -> set(fraction + STEP)
        else -> false
    }

private fun DrawScope.drawComparison(
    images: CompareImages,
    wipe: Wipe,
    accent: Color,
    halo: Color,
) {
    val pose = images.transform.value
    val origin = pose.screen(ImagePoint(MINIMUM, MINIMUM))
    val offset = IntOffset((origin.x * size.width).roundToInt(), (origin.y * size.height).roundToInt())
    val bounds = IntSize((size.width * pose.scale).roundToInt(), (size.height * pose.scale).roundToInt())
    val divider = wipe.fraction * size.width
    val thickness = LINE_DP.dp.toPx()
    clipRect {
        drawImage(images.earlier, dstOffset = offset, dstSize = bounds)
        if (!wipe.held) {
            clipRect(left = divider) { drawImage(images.later, dstOffset = offset, dstSize = bounds) }
            drawLine(accent, Offset(divider, MINIMUM), Offset(divider, size.height), thickness)
            val handle = Offset(divider, size.height * HANDLE_Y)
            drawCircle(halo, (HANDLE_DP + HALO_DP).dp.toPx(), handle)
            drawCircle(accent, HANDLE_DP.dp.toPx(), handle)
        }
        images.ring.value?.let {
            val at = pose.screen(it)
            val point = Offset(at.x * size.width, at.y * size.height)
            drawCircle(halo, HANDLE_DP.dp.toPx(), point, style = Stroke(thickness + HALO_DP.dp.toPx()))
            drawCircle(accent, HANDLE_DP.dp.toPx(), point, style = Stroke(thickness))
        }
    }
}

@Composable
private fun holdEarlier(
    wipe: Wipe,
    labels: CompareLabels,
    style: TextStyle,
) {
    var keyHeld by remember(wipe) { mutableStateOf(false) }
    BasicText(
        text = labels.holdEarlier,
        style = style,
        modifier =
            Modifier
                .testTag("compare_earlier")
                .sizeIn(minWidth = DIAMETER_DP.dp, minHeight = DIAMETER_DP.dp)
                .semantics {
                    role = Role.Button
                    stateDescription = if (wipe.held) labels.showingEarlier else labels.showingBoth
                    onClick {
                        wipe.switch()
                        true
                    }
                }.onKeyEvent { key ->
                    if (key.key != Key.Spacebar && key.key != Key.Enter) return@onKeyEvent false
                    keyHeld = key.type == KeyEventType.KeyDown
                    if (keyHeld) wipe.press() else wipe.release()
                    true
                }.onFocusChanged {
                    if (!it.isFocused && keyHeld) {
                        keyHeld = false
                        wipe.release()
                    }
                }.focusable()
                .holdWhilePressed(wipe),
    )
}

private fun Modifier.holdWhilePressed(wipe: Wipe): Modifier =
    pointerInput(wipe) {
        detectTapGestures(
            onPress = {
                wipe.press()
                try {
                    tryAwaitRelease()
                } finally {
                    wipe.release()
                }
            },
        )
    }
