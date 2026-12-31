package studio.surfaces.timeline

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.testkit.ViewFrames

/** A phone under a real finger, frame by frame. Made for a screen on which one px is one dp. */
internal class Glass(
    private val still: Boolean = false,
    language: String = "en",
    private val words: Lexicon = Words.of(language),
) {
    private val frames = ViewFrames()
    private var host: ComposeView? = null
    val screen get() = checkNotNull(host)
    var ticks = NONE
        private set
    var accent = Color.Unspecified
        private set

    fun show(
        content: @Composable () -> Unit,
        test: Glass.() -> Unit,
    ) = frames.mount { view ->
        host = view
        view.setContent {
            StudioTheme(reduceMotion = still) {
                accent = Studio.colors.accent
                CompositionLocalProvider(
                    LocalHapticPlayer provides { ticks++ },
                    LocalStudioLexicon provides words,
                ) { content() }
            }
        }
        pass(SETTLES)
        test()
    }

    /** Lets the time pass and lays out what is new, as the phone does before it draws. */
    fun pass(millis: Long = SETTLES) {
        frames.advance(millis)
        root().measureAndLayoutForTest()
        frames.advance(millis)
    }

    fun frame() = frames.advance(FRAME)

    /** What a finger moves before it is no tap any more. */
    val slop: Float get() = ViewConfiguration.get(screen.context).scaledTouchSlop.toFloat()

    fun at(
        type: Int,
        x: Float,
        y: Float,
        down: Long,
    ) {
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
            screen.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        frame()
    }

    /** A quick touch. */
    fun press(
        x: Float,
        y: Float,
    ) {
        val down = SystemClock.uptimeMillis()
        at(MotionEvent.ACTION_DOWN, x, y, down)
        at(MotionEvent.ACTION_UP, x, y, down)
    }

    /** A quick touch on what says this. */
    fun press(words: String) {
        val spot = place(words)
        press(spot.center.x, spot.center.y)
        pass()
    }

    fun back() {
        (screen.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        pass()
    }

    /** The dots of this colour on the glass between two heights. */
    fun dots(
        color: Color,
        rows: IntRange,
    ): Int {
        val (glass, ink) = drawn() to color.toArgb()
        return rows.sumOf { y -> (NONE until glass.width).count { x -> glass.getPixel(x, y) == ink } }
    }

    fun drawn(): Bitmap =
        Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888).also { screen.draw(Canvas(it)) }

    /** Every letter on the glass, as it falls. */
    fun written(): List<Written> = Pen(screen.width, screen.height).also(screen::draw).written

    /** All that can be read or heard now, in one line. */
    fun told(): String {
        val heard = nodes().flatMap { it.names + it.config.getOrNull(SemanticsProperties.PaneTitle).orEmpty() }
        return (written().map { it.words } + heard).joinToString(" ").split(Regex("\\s+")).joinToString(" ")
    }

    fun nodes(merged: Boolean = false): List<SemanticsNode> =
        root().semanticsOwner.getAllSemanticsNodes(mergingEnabled = merged)

    fun says(words: String): Boolean = nodes().any { it.isCalled(words) }

    /** Where these words stand on the glass, or what is called so without showing them. */
    fun place(words: String): Rect {
        val called = nodes().filter { it.isCalled(words) }
        return (called.firstOrNull { words in it.written } ?: called.first()).boundsInRoot
    }

    /** What he can do with [words] when he does not see them. */
    fun action(
        words: String,
        does: String,
    ): () -> Boolean =
        nodes(merged = true)
            .first { it.isCalled(words) && it.config.getOrNull(SemanticsActions.CustomActions) != null }
            .config[SemanticsActions.CustomActions]
            .single { it.label == does }
            .action

    /** What a reader hears as soon as it changes. */
    fun spoken(): List<String> =
        nodes(merged = true)
            .filter { SemanticsProperties.LiveRegion in it.config }
            .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    /** How far down what lies at the foot can still be pulled. */
    fun pulled(): Pair<Float, Float> {
        val sheet = nodes().firstNotNullOf { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }
        return sheet.value() to sheet.maxValue()
    }

    private fun root() = screen.getChildAt(NONE) as RootForTest

    private companion object {
        const val NONE = 0
        const val ONE = 1f
        const val FRAME = 16L
        const val SETTLES = 400L
    }
}

/** Where Mina's thread has this [time] while the whole of the later evening is in sight. */
internal fun Glass.minas(time: String): Offset {
    val name = place("Mina")
    val (top, foot) = name.bottom + BESIDE to screen.height - FOOT
    val (first, last, at) = listOf("21:10", "21:29", time).map { minuteOf(it).minutes }
    val axis = LaneAxis.whole(NightReach(first, last, (foot - top).toDouble()))
    return Offset(name.left + BESIDE, top + axis.y(at).toFloat())
}

private const val BESIDE = 4f
private const val FOOT = 64f

private val SemanticsNode.written: List<String>
    get() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

internal val SemanticsNode.names: List<String>
    get() = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + written

internal fun SemanticsNode.isCalled(words: String): Boolean = words in names
