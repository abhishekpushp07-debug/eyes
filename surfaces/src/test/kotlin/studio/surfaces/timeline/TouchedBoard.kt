package studio.surfaces.timeline

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.testkit.ViewFrames

/** Real touches of the phone on the real board. Made for a screen on which one px is one dp. */
internal class TouchedBoard(
    private val view: NightView,
    private val still: Boolean = false,
) {
    private val frames = ViewFrames()
    private var host: ComposeView? = null
    private var desk: NightDesk? = null
    var open by mutableStateOf(true)
    var ticks = NONE
        private set
    var accent = Color.Unspecified
        private set
    val axis get() = checkNotNull(view.axis)

    /** The height of all that stands over the threads. */
    val names get() = checkNotNull(host).height - axis.reach.height

    fun play(test: TouchedBoard.() -> Unit) =
        frames.mount { screen ->
            host = screen
            screen.setContent {
                StudioTheme(reduceMotion = still) {
                    accent = Studio.colors.accent
                    CompositionLocalProvider(LocalHapticPlayer provides { ticks++ }) {
                        if (open) nightBoard(view, Modifier.fillMaxSize()) { desk = it }
                    }
                }
            }
            pass(SETTLES)
            test()
        }

    /** Lets the time pass and lays out what is new, as the phone does before it draws. */
    fun pass(millis: Long) {
        frames.advance(millis)
        (host?.getChildAt(NONE) as RootForTest).measureAndLayoutForTest()
        frames.advance(millis)
    }

    fun frame() = frames.advance(FRAME)

    /** On the thread in [column], [y] dp under the names. */
    fun touch(
        type: Int,
        y: Float,
        down: Long = SystemClock.uptimeMillis(),
        column: Int = NONE,
    ) {
        at(type, checkNotNull(desk).columns.thread(column).toFloat(), names.toFloat() + y, down)
    }

    /** What a finger moves before it is no tap any more. */
    val slop: Float get() = ViewConfiguration.get(checkNotNull(host).context).scaledTouchSlop.toFloat()

    /** Anywhere on the board. */
    fun at(
        type: Int,
        x: Float,
        y: Float,
        down: Long,
    ) {
        val screen = checkNotNull(host)
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), type, x, y, NONE)
        try {
            screen.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        frame()
    }

    /** Several fingers on the glass, each under its number. Finger [id] does what [type] says. */
    fun fingers(
        type: Int,
        down: Long,
        id: Int,
        spots: Map<Int, Offset>,
    ) {
        val who = spots.keys.map { finger -> MotionEvent.PointerProperties().also { it.id = finger } }
        val where =
            spots.values.map { spot ->
                MotionEvent.PointerCoords().also {
                    it.x = spot.x
                    it.y = spot.y
                }
            }
        val does = type or (spots.keys.indexOf(id) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val now = SystemClock.uptimeMillis()
        val event =
            MotionEvent.obtain(
                down,
                now,
                does,
                spots.size,
                who.toTypedArray(),
                where.toTypedArray(),
                NONE,
                NONE,
                ONE,
                ONE,
                NONE,
                NONE,
                InputDevice.SOURCE_TOUCHSCREEN,
                NONE,
            )
        try {
            checkNotNull(host).dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        frame()
    }

    /** A quick touch anywhere on the board. */
    fun press(
        x: Float,
        y: Float,
    ) {
        val down = SystemClock.uptimeMillis()
        at(MotionEvent.ACTION_DOWN, x, y, down)
        at(MotionEvent.ACTION_UP, x, y, down)
    }

    /** The dots of this colour on the glass between two heights. */
    fun dots(
        color: Color,
        rows: IntRange,
    ): Int {
        val screen = checkNotNull(host)
        val glass = Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888)
        screen.draw(Canvas(glass))
        val ink = color.toArgb()
        return rows.sumOf { y -> (NONE until glass.width).count { x -> glass.getPixel(x, y) == ink } }
    }

    /** Where these words stand on the glass. */
    fun place(words: String): Rect {
        val every = (host?.getChildAt(NONE) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
        return every
            .first { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text == words }
            }.boundsInRoot
    }

    /** What a reader hears as soon as it changes. */
    fun spoken(): List<String> =
        (host?.getChildAt(NONE) as RootForTest)
            .semanticsOwner
            .getAllSemanticsNodes(mergingEnabled = true)
            .filter { SemanticsProperties.LiveRegion in it.config }
            .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    /** How far down what lies at the foot can still be pulled. */
    fun pulled(): Pair<Float, Float> {
        val every = (host?.getChildAt(NONE) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
        val sheet = every.firstNotNullOf { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }
        return sheet.value() to sheet.maxValue()
    }

    /** The last row of what lies at the foot, as his finger finds it. */
    fun pressLast(rows: Int) {
        val screen = checkNotNull(host)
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
        const val ONE = 1f
        const val FRAME = 16L
        const val HALF = 2f
        const val SETTLES = 400L
    }
}
