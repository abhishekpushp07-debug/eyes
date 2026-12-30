package studio.app.walk

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.roundToIntRect
import org.robolectric.shadows.ShadowSystemClock
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.sliceNodes
import studio.app.visibleAtCheckpoint
import java.time.Duration

/** The real app in Robolectric. Every press is a finger on the middle of the thing, not a call to its action. */
internal class RobolectricGlass(
    private val frames: ActivityFrames,
    private val player: SlicePlayer,
    private val leap: (Long) -> Unit,
    private val camera: (String, View, List<Seen>) -> Unit = { _, _, _ -> },
) : Glass {
    private var nodes: Map<Int, SemanticsNode> = emptyMap()

    override val shown: List<Seen>
        get() {
            val visible = player.root.sliceNodes().filter { it.visibleAtCheckpoint() }
            nodes = visible.associateBy { it.id }
            return visible
                .mapIndexed {
                    index,
                    node,
                    ->
                    node.seen(visible.drop(index.inc()))
                }.sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
        }

    override fun ink(place: Rect): Float {
        val frame = player.root.photo()
        val area = place.intersect(Rect(NONE, NONE, frame.width.toFloat(), frame.height.toFloat())).roundToIntRect()
        if (area.width <= EMPTY || area.height <= EMPTY) return NO_INK
        val colours = IntArray(area.width * area.height)
        frame.getPixels(colours, EMPTY, area.width, area.left, area.top, area.width, area.height)
        frame.recycle()
        val count = colours.toList().groupingBy { it }.eachCount()
        val ground = Color(count.maxBy { it.value }.key).luminance()
        return count.keys.maxOf { Color(it).luminance() against ground }
    }

    private infix fun Float.against(other: Float): Float = (maxOf(this, other) + FLARE) / (minOf(this, other) + FLARE)

    override fun press(it: Seen) {
        it.needs(Can.PRESS)
        finger(resting(it).bounds.center, SHORT_PRESS)
        settle()
    }

    /** Nobody touches a thing that still slides or whose list still grows. He waits until it lies still. */
    private fun resting(thing: Seen): Seen {
        var last = thing
        var still = NOT_YET
        repeat(REST) {
            frames.step()
            val now = shown.firstOrNull { it.id == thing.id } ?: return last
            still = if (now.bounds == last.bounds) still.inc() else NOT_YET
            if (still == STILL) return now
            last = now
        }
        return last
    }

    /** The way of a screen reader: the thing is asked to do what it does, and no finger comes near it. */
    fun click(it: Seen) = it.spoken(SemanticsActions.OnClick)

    fun longClick(it: Seen) = it.spoken(SemanticsActions.OnLongClick)

    private fun Seen.spoken(key: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>) {
        val press = node().config.getOrNull(key)?.action
        if (press?.invoke() != true) throw Lost("Does not answer: ${words.firstOrNull()}")
        settle()
    }

    override fun hold(it: Seen) {
        it.needs(Can.HOLD)
        finger(resting(it).bounds.center, LONG_PRESS)
        settle()
    }

    override fun act(
        it: Seen,
        name: String,
    ) {
        val config = it.node().config
        val named = config.getOrNull(SemanticsActions.CustomActions).orEmpty().singleOrNull { one -> one.label == name }
        val press = config.getOrNull(SemanticsActions.OnClick)?.takeIf { click -> click.label == name }?.action
        val done = named?.action?.invoke() ?: press?.invoke()
        if (done != true) throw Lost("No action \"$name\"")
        settle()
    }

    override fun step(
        it: Seen,
        up: Boolean,
    ) {
        val config = it.node().config
        val slider = config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)
        val set = config.getOrNull(SemanticsActions.SetProgress)?.action
        if (slider == null || set == null) throw Lost("Cannot slide ${it.words.firstOrNull()}")
        val step = slider.range.run { endInclusive - start } / slider.steps.inc()
        if (!set(slider.current + if (up) step else -step)) throw Lost("Does not slide: ${it.words.firstOrNull()}")
        settle()
    }

    override fun scroll(
        it: Seen,
        by: Float,
    ): Boolean {
        val range = it.node().config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
        val before = range?.value?.invoke()
        val list =
            it
                .node()
                .config
                .getOrNull(SemanticsActions.ScrollBy)
                ?.action
        val moved = list?.invoke(NONE, by) == true
        repeat(ROLL) { frames.step() }
        return moved && (before == null || before != range.value())
    }

    override fun type(
        into: Seen,
        text: String,
    ) {
        into.needs(Can.TYPE)
        val field = into.node().config[SemanticsActions.SetText].action
        if (field?.invoke(AnnotatedString(text)) != true) throw Lost("The field takes no words")
        settle()
    }

    override fun drag(
        from: Seen,
        to: Seen,
    ) {
        val way = to.bounds.center - from.bounds.center
        val points = (FIRST..STEPS).map { from.bounds.center + way * (it / STEPS.toFloat()) }
        finger(from.bounds.center, LONG_PRESS, points)
        settle()
    }

    override fun swipeUp() {
        val size = Offset(player.root.width.toFloat(), player.root.height.toFloat())
        val from = Offset(size.x * HALF, size.y * LOW)
        finger(from, SHORT_PRESS, (FIRST..STEPS).map { from - Offset(NONE, size.y * HALF * it / STEPS) })
        settle()
    }

    override fun back() {
        player.activity.onBackPressedDispatcher.onBackPressed()
        settle()
    }

    override fun pause(ms: Long) {
        var left = ms
        while (left > FRAME) {
            val step = minOf(left, LEAP) - FRAME
            ShadowSystemClock.advanceBy(Duration.ofMillis(step))
            leap(step)
            frames.step()
            left -= step + FRAME
        }
        frames.step()
    }

    override fun picture(name: String) = camera(name, player.root, shown)

    private fun settle() = repeat(SETTLE) { frames.step() }

    private fun Seen.needs(what: Can) {
        if (what !in can) throw Lost("Cannot $what ${words.firstOrNull()}")
    }

    private fun Seen.node(): SemanticsNode = nodes[id] ?: throw Lost("Gone before it was touched")

    private fun finger(
        at: Offset,
        hold: Long,
        path: List<Offset> = emptyList(),
    ) {
        val down = SystemClock.uptimeMillis()

        fun touch(
            action: Int,
            point: Offset,
        ) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, point.x, point.y, NO_META)
            try {
                player.root.dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
            frames.step()
        }
        touch(MotionEvent.ACTION_DOWN, at)
        pause(hold)
        path.forEach { touch(MotionEvent.ACTION_MOVE, it) }
        touch(MotionEvent.ACTION_UP, path.lastOrNull() ?: at)
    }

    private companion object {
        const val SHORT_PRESS = 48L
        const val LONG_PRESS = 640L
        const val LEAP = 352L
        const val SETTLE = 6

        /**
         * So many frames a list rolls after a named scroll, also when it stands at its end already. A touch before that
         * only stops it. Its clock starts with its first frame, so a [pause] in leaps would not bring it to its end.
         */
        const val ROLL = 32
        const val REST = 90
        const val STILL = 4
        const val NOT_YET = 0
        const val FIRST = 1
        const val STEPS = 8
        const val NONE = 0f
        const val HALF = 0.5f
        const val LOW = 0.7f
        const val NO_META = 0
        const val NO_INK = 1f
        const val EMPTY = 0

        /** Light that every glass throws back, as the rule for readable text counts it. */
        const val FLARE = 0.05f
    }
}

/** [above] is drawn after this node, so what covers its middle there takes the finger. */
private fun SemanticsNode.seen(above: List<SemanticsNode>): Seen {
    val covered =
        above.any {
            it.boundsInWindow.contains(boundsInWindow.center) && it.takesFinger() &&
                !it.isPartOf(this)
        }
    val can =
        if (covered || SemanticsProperties.Disabled in config) {
            emptySet()
        } else {
            buildSet {
                if (SemanticsActions.OnClick in config) add(Can.PRESS)
                if (SemanticsActions.OnLongClick in config) add(Can.HOLD)
                if (SemanticsActions.SetText in config) add(Can.TYPE)
                if (SemanticsActions.ScrollBy in config) add(Can.SCROLL)
                if (SemanticsActions.Dismiss in config) add(Can.DISMISS)
            }
        }
    val role = config.getOrNull(SemanticsProperties.Role)?.toString()
    return Seen(id, words(), role, boundsInWindow, can, names(), config.getOrNull(SemanticsProperties.Selected))
}

private fun SemanticsNode.takesFinger() = SemanticsActions.OnClick in config || SemanticsProperties.PaneTitle in config

private fun SemanticsNode.isPartOf(other: SemanticsNode) =
    generateSequence(parent) { it.parent }.any {
        it.id ==
            other.id
    }

private fun SemanticsNode.names() =
    config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label } +
        listOfNotNull(config.getOrNull(SemanticsActions.OnClick)?.label)

private fun SemanticsNode.words(): List<String> =
    config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text) +
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
        listOfNotNull(config.getOrNull(SemanticsProperties.StateDescription))
