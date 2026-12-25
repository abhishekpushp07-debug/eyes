package studio.apps.chat.media

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.collections.immutable.toPersistentList
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.attachmentSlot
import studio.render.fx.rate.FrameRateIntent
import studio.render.fx.rate.motionRate
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.text.TextCache
import studio.ui.kit.text.rememberTextCache
import studio.ui.phone.plugin.VoicePlayback

@Immutable
internal class VoiceNote(
    playback: VoicePlayback,
    val rate: VoiceRate,
    bars: List<Float>,
    val muted: Boolean = false,
    val current: () -> Boolean = { true },
) {
    constructor(
        playing: Boolean,
        playable: Boolean,
        rate: VoiceRate,
        bars: List<Float>,
        muted: Boolean = false,
    ) : this(VoicePlayback(playing = playing, unavailable = !playable), rate, bars, muted)

    val playing = playback.playing
    val playable = !playback.unavailable
    val bars = bars.toPersistentList()

    /** With the sound off a press could do nothing, so nothing invites one. */
    val silent get() = playable && muted
}

internal data class VoiceControls(
    val toggle: () -> Unit,
    val rate: (VoiceRate) -> Unit,
)

private const val START = 0f
private const val FULL = 1f
private const val CENTER = 0.5f
private const val BAR_HEIGHT = 0.28f
private const val BAR_WIDTH = 0.64f
private const val MIN_AMPLITUDE = 0.12f
private const val ZERO_MS = 0L
private const val START_FRAME = 0L
private const val NEXT_FRAME = 1L
internal const val COUNTDOWN_LABELS = 2

@Composable
internal fun voiceBubbleView(
    note: VoiceNote,
    head: VoicePlayhead,
    actions: VoiceControls,
    modifier: Modifier = Modifier,
    transcript: @Composable () -> Unit,
) {
    val palette = LocalMediaPalette.current
    Column(modifier.background(palette.surface, MediaTokens.rounded).padding(MediaTokens.gap)) {
        voiceRow(note, head, actions, Modifier.fillMaxWidth())
        voiceCaption(note, transcript)
    }
}

/** The timeline reserves only the controls. Text below them can expand without shrinking the touch targets. */
@Composable
internal fun reservedVoiceBubble(
    size: PixelSize,
    note: VoiceNote,
    head: VoicePlayhead,
    actions: VoiceControls,
    transcript: @Composable () -> Unit,
) {
    attachmentSlot(size, LocalMediaPalette.current.surface, caption = { voiceCaption(note, transcript) }) {
        val frame = Modifier.fillMaxWidth().padding(horizontal = MediaTokens.gap, vertical = MediaTokens.small)
        voiceRow(note, head, actions, frame)
    }
}

@Composable
private fun voiceCaption(
    note: VoiceNote,
    transcript: @Composable () -> Unit,
) {
    val words = LocalMediaWords.current
    if (!note.playable) mediaText(words.text(LexKeys.MEDIA_UNAVAILABLE), style = MediaTokens.detail)
    if (note.silent) mediaText(words.text(LexKeys.MEDIA_SOUND_OFF), style = MediaTokens.detail)
    transcript()
}

@Composable
private fun voiceRow(
    note: VoiceNote,
    head: VoicePlayhead,
    actions: VoiceControls,
    modifier: Modifier,
) {
    val palette = LocalMediaPalette.current
    val touch = Modifier.sizeIn(minWidth = MediaTokens.touch, minHeight = MediaTokens.touch)
    key(head) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            if (note.silent) return@Row waveform(note, head, Modifier.weight(FULL))
            val description =
                LocalMediaWords.current.text(
                    if (note.playing) LexKeys.MEDIA_PAUSE else LexKeys.MEDIA_PLAY,
                )
            Box(
                touch
                    .semantics { contentDescription = description }
                    .mediaAction(note.playable, note.current, actions.toggle),
                contentAlignment = Alignment.Center,
            ) {
                val glyph = if (note.playing) Icons.Pause else Icons.Play
                Icon(glyph, null, Modifier.size(MediaTokens.icon), palette.accent)
            }
            waveform(note, head, Modifier.weight(FULL))
            mediaText(
                note.rate.label,
                touch
                    .mediaAction(note.playable, note.current) { actions.rate(note.rate.next()) }
                    .wrapContentSize(),
                MediaTokens.detail,
                palette.accent,
            )
        }
    }
}

/** Resolve the fixed slot once, then share one layout across all frames within a second. */
internal class VoiceLabels(
    private val cache: TextCache,
    private val time: TextStyle,
    private val head: VoicePlayhead,
) {
    private val minimum = cache.layout("00:00", time, Constraints.Infinity).size
    private var second = head.secondsLeft(ZERO_MS)
    private var displayed = cache.layout(voiceTime(second), time, Constraints.Infinity)
    val size = if (displayed.size.width > minimum.width) displayed.size else minimum

    fun remaining(position: Long): TextLayoutResult {
        val next = head.secondsLeft(position)
        if (second != next) {
            displayed = cache.layout(voiceTime(next), time, Constraints.Infinity)
            second = next
        }
        return displayed
    }
}

@Composable
private fun waveform(
    note: VoiceNote,
    head: VoicePlayhead,
    modifier: Modifier,
) {
    val palette = LocalMediaPalette.current
    val cache = rememberTextCache(COUNTDOWN_LABELS)
    val time = MediaTokens.detail.copy(color = palette.ink)
    val labels = remember(cache, time, head) { VoiceLabels(cache, time, head) }
    val timeSize = labels.size
    val pulse = remember(head) { mutableLongStateOf(START_FRAME) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val advancing =
        note.playing && !LocalInspectionMode.current &&
            lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    LaunchedEffect(head, advancing) {
        while (advancing) withFrameNanos { pulse.longValue = it }
    }
    val labelWidth = timeSize.width + with(LocalDensity.current) { MediaTokens.gap.toPx() }
    // A note that stands still has no frames of its own. The finger that moves its place draws one.
    val moved = remember(pulse) { { pulse.longValue += NEXT_FRAME } }
    val actions = if (note.playable && !note.muted) Modifier.seek(head, labelWidth, note.current, moved) else Modifier
    val rate = modifier.motionRate(FrameRateIntent.WAVEFORM, advancing && !Studio.reduceMotion)
    Canvas(rate.height(MediaTokens.touch).then(actions)) {
        // Read the frame only in draw, keeping both the time and bars out of composition.
        if (pulse.longValue >= START_FRAME) {
            val width = (size.width - labelWidth).coerceAtLeast(START)
            val position = head.position
            bars(note.bars, width, head.fraction(position), palette)
            val origin = Offset(size.width - timeSize.width, (size.height - timeSize.height) * CENTER)
            drawText(labels.remaining(position), topLeft = origin)
        }
    }
}

@Composable
private fun Modifier.seek(
    head: VoicePlayhead,
    labelWidth: Float,
    current: () -> Boolean,
    moved: () -> Unit,
): Modifier {
    val target = remember(head) { mutableStateOf<VoicePlayhead?>(head) }
    DisposableEffect(target) {
        onDispose { target.value = null }
    }
    val name = LocalMediaWords.current.text(LexKeys.MEDIA_SEEK)
    return semantics {
        contentDescription = name
        progressBarRangeInfo = ProgressBarRangeInfo(head.fraction(), START..FULL)
        setProgress { (current() && target.value?.seek(it, FULL) == true).also { moved() } }
    }.pointerInput(head, labelWidth) {
        detectTapGestures {
            head.seek(it.x, size.width - labelWidth)
            moved()
        }
    }.pointerInput(head, labelWidth) {
        detectHorizontalDragGestures { change, _ ->
            change.consume()
            head.seek(change.position.x, size.width - labelWidth)
            moved()
        }
    }
}

private fun DrawScope.bars(
    amplitudes: List<Float>,
    width: Float,
    fraction: Float,
    palette: MediaPalette,
) {
    if (amplitudes.isEmpty() || width <= START) return
    val stride = width / amplitudes.size
    val y = size.height * CENTER
    amplitudes.forEachIndexed { index, level ->
        val x = (index + CENTER) * stride
        val rise = size.height * BAR_HEIGHT * level.coerceIn(MIN_AMPLITUDE, FULL)
        val shade = if (x <= fraction * width) palette.accent else palette.muted
        drawLine(shade, Offset(x, y - rise), Offset(x, y + rise), stride * BAR_WIDTH, StrokeCap.Round)
    }
}
