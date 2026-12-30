package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** Real touches of the phone on the real board. */
internal class TouchedBoard(
    private val view: NightView,
    still: Boolean = false,
    language: String = "en",
) {
    private val glass = Glass(still, language)
    private var desk: NightDesk? = null
    var open by mutableStateOf(true)
    val ticks get() = glass.ticks
    val accent get() = glass.accent
    val slop get() = glass.slop
    val axis get() = checkNotNull(view.axis)

    /** The height of all that stands over the threads. */
    val names get() = glass.screen.height - axis.reach.height

    fun play(test: TouchedBoard.() -> Unit) =
        glass.show({ if (open) nightBoard(view, Modifier.fillMaxSize()) { desk = it } }) { test() }

    fun pass(millis: Long) = glass.pass(millis)

    fun frame() = glass.frame()

    /** On the thread in [column], [y] dp under the names. */
    fun touch(
        type: Int,
        y: Float,
        down: Long = SystemClock.uptimeMillis(),
        column: Int = NONE,
    ) = at(type, checkNotNull(desk).columns.thread(column).toFloat(), names.toFloat() + y, down)

    /** Anywhere on the board. */
    fun at(
        type: Int,
        x: Float,
        y: Float,
        down: Long,
    ) = glass.at(type, x, y, down)

    fun fingers(
        type: Int,
        down: Long,
        id: Int,
        spots: Map<Int, Offset>,
    ) = glass.fingers(type, down, id, spots)

    fun press(
        x: Float,
        y: Float,
    ) = glass.press(x, y)

    fun written(): List<Written> = glass.written()

    fun told(): String = glass.told()

    fun spoken(): List<String> = glass.spoken()

    fun dots(rows: IntRange): Int = glass.dots(accent, rows)

    fun place(words: String): Rect = glass.place(words)

    /** The colour beside the middle of the first thread at this minute. */
    fun ink(minute: Double): Int =
        glass.drawn().getPixel(
            checkNotNull(desk).columns.thread(NONE).toInt() + BESIDE,
            (names + axis.y(minute)).toInt(),
        )

    val words: NightWords get() = checkNotNull(desk).words

    fun pulled(): Pair<Float, Float> = glass.pulled()

    /** What a finger would find down the thread in [column], dp by dp. */
    fun found(column: Int): List<Touched> {
        val desk = checkNotNull(desk)
        val x = desk.columns.thread(column)
        return (NONE until axis.reach.height.toInt()).map { view.under(x, it.toDouble(), desk) }
    }

    /** The last row of what lies at the foot, as his finger finds it. */
    fun pressLast(rows: Int) {
        val screen = glass.screen
        press(screen.width / HALF, screen.height - view.peek.height.toFloat() / rows / HALF)
        pass(SETTLES)
    }

    fun tap(
        y: Float,
        column: Int = NONE,
    ) {
        val down = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, y, down, column)
        touch(MotionEvent.ACTION_UP, y, down, column)
        pass(SETTLES)
    }

    private companion object {
        const val NONE = 0
        const val HALF = 2f
        const val BESIDE = 2
        const val SETTLES = 400L
    }
}
