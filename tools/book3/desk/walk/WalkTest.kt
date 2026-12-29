package studio.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.kernel.WallClock
import java.io.File

/** Pictures are read by a real thread, as on a phone. The queue of the tests stands on the main thread, and there the app refuses to read them. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class WalkApp : FrameApp() {
    private val time =
        object : WallClock {
            override fun monotonicMs(): Long = tasks.scheduler.currentTime

            override fun epochMs(): Long = tasks.scheduler.currentTime
        }

    override fun createGraph(): AppGraph = TestGraph(tasks.dispatchers.copy(io = Dispatchers.IO), source(), time).graph
}

/**
 * The real app, played by somebody who sits outside: he writes one order into `in`, and gets a picture and what the screen says.
 * Not a test and not part of the app. `walk.sh` copies it into a worktree of its own and starts it without Gradle.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [SliceAudio::class], sdk = [Config.NEWEST_SDK], application = WalkApp::class, qualifiers = "w360dp-h740dp-hdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class WalkTest {
    @get:Rule val frames = ActivityFrames()

    private val desk = File(checkNotNull(System.getProperty("walk.dir")))
    private val order = File(desk, "in")
    private var turn = 0

    @Test
    fun walk() =
        SlicePlayer(frames).use { player ->
            player.advanceUntil("catalog") { player.host.startup.value != null }
            player.settle(FIRST)
            answer(player, "start")
            while (true) {
                val text = order.takeIf { it.exists() }?.readText()?.trim()
                if (text == null) {
                    Thread.sleep(PAUSE)
                    continue
                }
                order.delete()
                if (text == "stop") break
                val said = runCatching { for (line in text.lines()) player.obey(line.trim().split(Regex("\\s+"))) }
                answer(player, text, said.exceptionOrNull())
            }
        }

    private fun SlicePlayer.obey(words: List<String>) {
        val numbers = words.drop(1).mapNotNull { it.toFloatOrNull()?.times(activity.resources.displayMetrics.density) }
        when (words.first()) {
            "look" -> settle()
            // Files are read by a real thread, so real time has to pass as well.
            "wait" -> repeat((words[1].toInt() / FRAME).coerceAtLeast(1)) { settle(1).also { Thread.sleep(1) } }
            "tap" -> fingers(listOf(numbers.take(2)), 1)
            "hold" -> fingers(listOf(numbers.take(2)), LONG)
            "drag" -> fingers(listOf(numbers), words.getOrNull(5)?.toInt()?.div(FRAME) ?: SLOW)
            // Two fingers: x1 y1 to x2 y2 and x3 y3 to x4 y4.
            "pinch" -> fingers(listOf(numbers.take(4), numbers.drop(4)), SLOW)
            "back" -> activity.onBackPressedDispatcher.onBackPressed()
            // By the screen reader: `do 12` presses the twelfth thing, `do 12 3` takes its third extra action or moves a slider to 3.
            "do" -> check(speak(words[1].toInt(), words.getOrNull(2)?.toFloat())) { "It did nothing" }
            else -> error("Unknown order")
        }
        settle(AFTER)
    }

    private fun SlicePlayer.speak(
        which: Int,
        extra: Float?,
    ): Boolean {
        val node = spoken()[which]
        if (extra == null) return checkNotNull(node.action()) { "Nothing to press" }()
        // A slider has no extra actions: the number is the place it is moved to.
        return node.config.getOrNull(SemanticsActions.SetProgress)?.action?.invoke(extra)
            ?: node.config[SemanticsActions.CustomActions][extra.toInt()].action()
    }

    private fun SlicePlayer.fingers(
        ways: List<List<Float>>,
        steps: Int,
    ) {
        val window = root
        val down = SystemClock.uptimeMillis()

        fun send(
            action: Int,
            part: Float,
            count: Int = ways.size,
        ) {
            val touches =
                ways.take(count).map { way ->
                    MotionEvent.PointerCoords().apply {
                        x = way[0] + ((way.getOrNull(2) ?: way[0]) - way[0]) * part
                        y = way[1] + ((way.getOrNull(3) ?: way[1]) - way[1]) * part
                        pressure = 1f
                        size = 1f
                    }
                }
            val names =
                touches.indices.map {
                    MotionEvent.PointerProperties().apply {
                        id = it
                        toolType = MotionEvent.TOOL_TYPE_FINGER
                    }
                }
            val event =
                MotionEvent.obtain(
                    down, SystemClock.uptimeMillis(), action, count, names.toTypedArray(), touches.toTypedArray(),
                    0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0,
                )
            window.dispatchTouchEvent(event)
            event.recycle()
            settle(1)
        }
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        send(MotionEvent.ACTION_DOWN, 0f, 1)
        if (ways.size > 1) send(MotionEvent.ACTION_POINTER_DOWN or second, 0f)
        for (step in 1..steps) send(MotionEvent.ACTION_MOVE, step / steps.toFloat())
        if (ways.size > 1) send(MotionEvent.ACTION_POINTER_UP or second, 1f)
        send(MotionEvent.ACTION_UP, 1f, 1)
    }

    /** What a screen reader stops at, in its order. */
    private fun SlicePlayer.spoken(): List<SemanticsNode> =
        nodes()
            .filter { node ->
                !node.boundsInRoot.isEmpty && (node.labels().isNotEmpty() || SemanticsActions.CustomActions in node.config)
            }.sortedWith(compareBy({ it.boundsInRoot.top.toInt() / ROW }, { it.boundsInRoot.left }))

    private fun answer(
        player: SlicePlayer,
        text: String,
        fault: Throwable? = null,
    ) {
        turn++
        val name = "%03d".format(turn)
        photo(player.root, File(desk, "$name.png"))
        val density = player.activity.resources.displayMetrics.density
        val lines =
            player.spoken().mapIndexed { index, node ->
                val box = node.boundsInRoot
                val place = "%.0f,%.0f".format(box.center.x / density, box.center.y / density)
                val press = if (node.action() != null) " [press]" else ""
                val state = node.config.getOrNull(SemanticsProperties.StateDescription)?.let { " ($it)" }.orEmpty()
                val slide =
                    node.config
                        .getOrNull(SemanticsProperties.ProgressBarRangeInfo)
                        ?.takeIf { SemanticsActions.SetProgress in node.config }
                        ?.run { " [slide ${range.start}..${range.endInclusive}, now $current]" }
                        .orEmpty()
                val more =
                    node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().withIndex()
                        .joinToString("") { (number, action) -> "\n       extra $number: ${action.label}" }
                "$index  $place  ${node.labels().distinct().joinToString(" | ")}$state$press$slide$more"
            }
        val head = "# $name  $text" + fault?.let { "\nFAULT ${it.javaClass.simpleName}: ${it.message}" }.orEmpty()
        val file = File(desk, "$name.part")
        file.writeText((listOf(head) + lines).joinToString("\n", postfix = "\n"))
        file.renameTo(File(desk, "$name.txt"))
    }

    private fun photo(
        root: View,
        file: File,
    ) {
        val picture =
            object : Picture() {
                override fun getWidth() = root.width

                override fun getHeight() = root.height

                override fun requiresHardwareAcceleration() = true

                override fun draw(canvas: Canvas) = root.draw(canvas)
            }
        val frame = Bitmap.createBitmap(picture, root.width, root.height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
        frame.recycle()
    }

    private companion object {
        const val FIRST = 60
        const val AFTER = 30
        const val SLOW = 30
        const val LONG = 45
        const val FRAME = 16
        const val PAUSE = 100L
        const val ROW = 24
    }
}
