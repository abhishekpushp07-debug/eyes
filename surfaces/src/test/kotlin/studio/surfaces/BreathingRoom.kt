@file:Suppress("MagicNumber") // Pixels and milliseconds.

package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import studio.surfaces.hearing.Breath
import studio.surfaces.hearing.BreathTime
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.RecordRow
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.hearing
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import kotlin.test.assertTrue

/** The room in the last moments before an answer, with a real finger on the glass and a clock to the millisecond. */
internal class BreathingRoom(
    val given: MutableList<Boolean>,
) {
    lateinit var screen: SpokenScreen
    lateinit var glass: View
    lateinit var frames: BroadcastFrameClock

    /** What his fingers felt, and how often he went to look for a paper. */
    val felt = mutableListOf<Any>()
    var fetched = 0
    val state = HearingState(lastQuestion.number - ONE).apply { table.has(papers) }
    var sheet by mutableStateOf(questionPage)
    val breath get() = sheet.breath
    private var down = 0L

    /** Moves with the frames, to the millisecond. */
    private var clock = 0L

    fun pass(ms: Long) {
        val end = clock + ms
        while (clock < end) {
            val step = minOf(FRAME, end - clock)
            clock += step
            screen.advance(step)
        }
    }

    fun begins(time: BreathTime) {
        sheet = questionPage.copy(breath = Breath(time, { clock }, given::add))
    }

    fun timed() = BreathTime(WHOLE_BREATH, untilMs = clock + WHOLE_BREATH)

    /** So long after the first moment of the breath. */
    fun touchAt(ms: Long) {
        pass(ms)
        touch()
    }

    fun touch() {
        finger(MotionEvent.ACTION_DOWN)
        finger(MotionEvent.ACTION_UP)
    }

    fun finger(
        action: Int,
        x: Float = glass.width / 2f,
    ) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) down = now
        val event = MotionEvent.obtain(down, now, action, x, glass.height - EDGE, 0)
        try {
            assertTrue(glass.dispatchTouchEvent(event) || action == MotionEvent.ACTION_UP)
        } finally {
            event.recycle()
        }
    }

    fun button(label: String) = screen.nodes().firstOrNull { it.clickable && it.label == label }

    fun places(which: (SemanticsNode) -> Boolean): List<Rect> = screen.nodes().filter(which).map { it.boundsInRoot }

    /** How often anything on the screen was composed. */
    fun changes(): Long = Recomposer.runningRecomposers.value.sumOf { it.changeCount }
}

/** What the room was told, in order. [from] is the breath that begins as soon as the page stands. */
internal fun breathing(
    from: BreathTime? = BreathTime(WHOLE_BREATH),
    still: Boolean = true,
    play: BreathingRoom.() -> Unit,
): List<Boolean> {
    val room = BreathingRoom(mutableListOf())
    spokenScreen({
        room.glass = LocalView.current
        room.frames = rememberCoroutineScope().coroutineContext[MonotonicFrameClock] as BroadcastFrameClock
        StudioTheme(dark = false, reduceMotion = still) {
            CompositionLocalProvider(LocalHapticPlayer provides { room.felt += it }) {
                hearingDesk {
                    hearing(
                        room.sheet,
                        hearingRoom,
                        room.state,
                        HearingActs({ _, _, _ -> }, { room.fetched++ }),
                    )
                }
            }
        }
    }) {
        room.screen = this
        val _ = nodes()
        if (from != null) room.begins(if (from.untimed) from else room.timed())
        room.play()
    }
    return room.given
}

internal const val WHOLE_BREATH = 8_000L
private const val FRAME = 16L
private const val EDGE = 24f
internal val lastQuestion =
    RecordRow(lines.size + ONE, "Theo", "So it was the driver you saw at the gate?", spokenMs = 1_800L)
internal val comingAnswer = RecordRow(lastQuestion.number + ONE, "Nell", "It was him.")
internal val questionPage = RecordSheet(TITLE, lines.adding(lastQuestion))
