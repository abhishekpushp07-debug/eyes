package studio.surfaces.search

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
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
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import kotlin.math.roundToInt

internal class TimeControls(
    days: Set<StoryDate>,
    val count: (StoryInstant, StoryInstant) -> Int,
    val update: (TimeSearch<StoryDate>) -> Unit,
    val label: (Handle) -> String,
    val countLabel: (Int) -> String,
) {
    val days = days.toPersistentSet()
}

@Composable
internal fun TimeStrip(
    window: TimeSearch<StoryDate>,
    controls: TimeControls,
) {
    if (window.day !in controls.days) return
    val words = Studio.lexicon
    val start = StoryInstant(window.day, StoryClock(window.start))
    val end = StoryInstant(window.day, StoryClock(window.end))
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
        Text(controls.countLabel(controls.count(start, end)), style = Studio.type.label)
        RangeTrack(window, controls)
        for (handle in Handle.entries) {
            val value = window.minute(handle)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Text(
                    words.text(
                        LexKeys.SEARCH_HANDLE,
                        "label" to controls.label(handle),
                        "time" to StoryClock(value).format(),
                    ),
                    style = Studio.type.label,
                )
                for (step in STEPS) {
                    QuietButton(words.adjustment(step), { controls.update(window.moved(handle, value + step)) })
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
        val lower = if (handle == Handle.START) FIRST_MINUTE else window.start
        val upper = if (handle == Handle.START) window.end else LAST_MINUTE
        contentDescription = controls.label(handle)
        stateDescription = StoryClock(minute).format()
        progressBarRangeInfo = ProgressBarRangeInfo(minute.toFloat(), lower.toFloat()..upper.toFloat())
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

private fun TimeSearch<StoryDate>.minute(handle: Handle) = if (handle == Handle.START) start else end

private fun Lexicon.adjustment(step: Int) =
    text(LexKeys.CLOCK_ADJUST, "delta" to if (step > FIRST_MINUTE) "+$step" else step.toString())

private const val TOUCH = 48
private const val RADIUS = 7
private const val BAR = 3
private const val TWO = 2
private const val MIN_SPAN = 1
private const val ONE_MINUTE = 1
private const val TEN_MINUTES = 10
private val STEPS = listOf(-TEN_MINUTES, -ONE_MINUTE, ONE_MINUTE, TEN_MINUTES)
