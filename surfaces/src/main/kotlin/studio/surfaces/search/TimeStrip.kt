package studio.surfaces.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentSet
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.minimumTouchTarget
import kotlin.math.roundToInt

internal class TimeControls(
    days: Set<StoryDate>,
    private val countBetween: (StoryInstant, StoryInstant) -> Int,
    val update: (TimeSearch<StoryDate>) -> Unit,
    val label: (Handle) -> String,
    val countLabel: (Int) -> String,
) {
    val days = days.toPersistentSet()

    fun count(window: TimeSearch<StoryDate>): Int {
        val start = StoryInstant(window.day, StoryClock(window.start))
        val end = StoryInstant(window.day, StoryClock(window.end))
        return countBetween(start, end)
    }
}

@Composable
internal fun TimeStrip(
    window: TimeSearch<StoryDate>,
    controls: TimeControls,
) {
    if (window.day !in controls.days) return
    val words = Studio.lexicon
    var editing by remember(window.day) { mutableStateOf<Handle?>(null) }
    Column(Modifier.fillMaxWidth().padding(Studio.dimens.space12)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (day in controls.days) {
                QuietButton(
                    day.format(),
                    { controls.update(window.selectDay(day, controls.days)) },
                    Modifier.semantics { selected = day == window.day },
                )
            }
        }
        Text(controls.countLabel(controls.count(window)), style = Studio.type.label)
        val active = editing
        if (active == null) {
            RangeTrack(window, controls)
            TimePickers(window, controls) { editing = it }
        } else {
            val label = controls.label(active)
            MinutePicker(label, window, active, { editing = null }) { time ->
                if (editing == active) {
                    editing = null
                    controls.update(window.moved(active, time))
                }
            }
        }
    }
}

@Composable
private fun TimePickers(
    window: TimeSearch<StoryDate>,
    controls: TimeControls,
    edit: (Handle) -> Unit,
) {
    val words = Studio.lexicon
    for (handle in Handle.entries) {
        val value = window.minute(handle)
        val label = controls.label(handle)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val open = Modifier.weight(FILL).clickable(role = Role.Button) { edit(handle) }
            Box(open.minimumTouchTarget(), contentAlignment = Alignment.CenterStart) {
                val text = words.text(LexKeys.SEARCH_HANDLE, "label" to label, "time" to StoryClock(value).format())
                Text(text, style = Studio.type.label)
            }
            for (step in STEPS) {
                Pressable(
                    { controls.update(window.moved(handle, value + step)) },
                    description = words.adjustment(step),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(step.signed(), style = Studio.type.label, color = Studio.colors.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeTrack(
    window: TimeSearch<StoryDate>,
    controls: TimeControls,
) {
    val words = Studio.lexicon
    val current by rememberUpdatedState(window)
    val latest by rememberUpdatedState(controls.update)
    BoxWithConstraints(Modifier.fillMaxWidth().height((TOUCH * TWO).dp)) {
        val span = (maxWidth - TOUCH.dp).coerceAtLeast(MIN_SPAN.dp)
        val width = with(LocalDensity.current) { span.toPx() }
        trackLine(window, width)
        // Opposite lanes leave both targets reachable even when their minutes coincide.
        for (handle in Handle.entries) {
            val value = window.minute(handle)
            val lane = if (handle == Handle.START) FIRST_MINUTE.dp else TOUCH.dp
            Box(
                Modifier
                    .offset(span * (value.toFloat() / LAST_MINUTE), lane)
                    .size(TOUCH.dp)
                    .keyboardMinute { change -> latest(current.moved(handle, current.minute(handle) + change)) }
                    .pointerInput(handle, width) {
                        var position = FIRST_MINUTE.toFloat()
                        detectHorizontalDragGestures(
                            onDragStart = { position = current.minute(handle).toFloat() },
                        ) { event, delta ->
                            event.consume()
                            position =
                                (position + delta * LAST_MINUTE / width).coerceIn(
                                    FIRST_MINUTE.toFloat(),
                                    LAST_MINUTE.toFloat(),
                                )
                            latest(current.moved(handle, position.roundToInt()))
                        }
                    }.adjustableMinute(window, handle, controls, words),
            )
        }
    }
}

private fun Modifier.keyboardMinute(adjust: (Int) -> Unit): Modifier =
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val step = if (event.isShiftPressed) TEN_MINUTES else ONE_MINUTE
        when (event.key) {
            Key.DirectionLeft -> adjust(-step)
            Key.DirectionRight -> adjust(step)
            else -> return@onKeyEvent false
        }
        true
    }.focusable()

@Composable
private fun trackLine(
    window: TimeSearch<StoryDate>,
    width: Float,
) {
    val accent = Studio.colors.accent
    val ink = Studio.colors.onSurfaceMedium
    Canvas(Modifier.fillMaxWidth().height((TOUCH * TWO).dp)) {
        val zero = TOUCH.dp.toPx() / TWO
        val left = zero + width * window.start / LAST_MINUTE
        val right = zero + width * window.end / LAST_MINUTE
        val middle = size.height / TWO
        drawLine(ink, Offset(zero, middle), Offset(zero + width, middle), density)
        drawLine(accent, Offset(left, middle), Offset(right, middle), BAR.dp.toPx())
        for ((x, y) in listOf(left to zero, right to middle + zero)) {
            drawLine(accent, Offset(x, y), Offset(x, middle), BAR.dp.toPx())
            drawCircle(accent, RADIUS.dp.toPx(), Offset(x, y))
        }
    }
}

private fun Modifier.adjustableMinute(
    window: TimeSearch<StoryDate>,
    handle: Handle,
    controls: TimeControls,
    words: Lexicon,
): Modifier =
    semantics {
        val minute = window.minute(handle)
        val limits = window.limits(handle)
        contentDescription = controls.label(handle)
        stateDescription = StoryClock(minute).format()
        progressBarRangeInfo =
            ProgressBarRangeInfo(
                minute.toFloat(),
                limits.first.toFloat()..limits.last.toFloat(),
                (limits.last - limits.first).dec().coerceAtLeast(FIRST_MINUTE),
            )
        setProgress { value ->
            if (!value.isFinite()) return@setProgress false
            val next = window.moved(handle, value.roundToInt())
            if (next != window) controls.update(next)
            next != window
        }
        customActions =
            STEPS.map { step ->
                CustomAccessibilityAction(words.adjustment(step)) {
                    val next = window.moved(handle, minute + step)
                    if (next != window) controls.update(next)
                    next != window
                }
            }
    }

private fun Int.signed() = if (this > FIRST_MINUTE) "+$this" else toString()

private fun Lexicon.adjustment(step: Int) = text(LexKeys.CLOCK_ADJUST, "delta" to step.signed())

private const val FILL = 1f
private const val TOUCH = 48
private const val RADIUS = 7
private const val BAR = 3
private const val TWO = 2
private const val MIN_SPAN = 1
private const val ONE_MINUTE = 1
private const val TEN_MINUTES = 10
private val STEPS = listOf(-TEN_MINUTES, -ONE_MINUTE, ONE_MINUTE, TEN_MINUTES)
