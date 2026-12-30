@file:Suppress("MagicNumber")

package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.app.select
import studio.engine.session.SessionStatus
import java.io.File
import kotlin.math.abs
import kotlin.math.sign
import kotlin.test.assertEquals

/**
 * Somebody who plays Phase 62 in the whole app and writes a diary: every page he comes to, as a picture and in words, and every
 * moment in which he did not know what to do. It lies in app/build/reports/bench-walk.
 */
internal class BenchWalk(
    val player: SlicePlayer,
    name: String,
) {
    private val folder = File("build/reports/bench-walk/$name").apply { deleteRecursively() }.apply { mkdirs() }
    private val diary = File(folder, "diary.txt")
    private val began = SystemClock.uptimeMillis()
    private var pages = 0

    fun enter() {
        player.advanceUntil("catalog") { player.host.startup.value != null }
        player.advanceUntil("library") { player.nodes().any { it.action() != null } }
        player.select("title", "Three Notes")
        player.tap("play", "Play")
        player.advanceUntil("title open") {
            player.host.state.value is RootState.InTitle && player.host.title.value != null
        }
    }

    /** Until the story asks its next question, and through its sheet into the tool. */
    fun ask(name: String) {
        player.reachDecision()
        wait(1.6)
        see("asked: $name")
        touch("TAPE")
        wait(0.8)
        see("the bench: $name")
        val question = checkNotNull(player.state.interaction).prompt
        assertEquals(1, player.nodes().count { question in it.labels() }, "The question stays in sight")
    }

    /** The story itself says whether the answer was the right one. */
    fun answered(reply: String) {
        player.advanceUntil(reply) { shows(reply) }
        see("answered")
    }

    fun back() {
        player.activity.onBackPressedDispatcher.onBackPressed()
        wait(0.8)
    }

    fun wait(seconds: Double) = player.settle((seconds * 1000 / 16).toInt())

    /** What is written on the glass, or spoken where nothing is written. */
    fun shows(words: String) = player.nodes().any { node -> node.labels().any { words in it } }

    fun wonder(why: String) {
        see("does not know")
        diary.appendText("??  $why\n")
    }

    fun see(stage: String) {
        val second = (SystemClock.uptimeMillis() - began) / 1000
        diary.appendText("\n## ${++pages}  $stage  ($second s)\n")
        for (node in player.nodes()) {
            val state = node.config.getOrNull(SemanticsProperties.StateDescription)
            val words = node.labels().distinct()
            if ((words.isEmpty() && state == null) || node.boundsInWindow.isEmpty) continue
            val press = if (node.action() != null) "*" else " "
            val live = if (SemanticsProperties.LiveRegion in node.config) "~" else " "
            diary.appendText("$press$live $words ${state.orEmpty()}\n")
        }
        val page = stage.map { if (it.isLetterOrDigit()) it else '-' }.joinToString("")
        picture(File(folder, "%02d-%s.png".format(pages, page)))
    }

    private fun picture(file: File) {
        val root = player.root
        val drawn =
            object : Picture() {
                override fun getWidth() = root.width

                override fun getHeight() = root.height

                override fun requiresHardwareAcceleration() = true

                override fun draw(canvas: Canvas) = root.draw(canvas)
            }
        val frame = Bitmap.createBitmap(drawn, root.width, root.height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
        frame.recycle()
    }

    private fun find(label: String): SemanticsNode =
        player.nodes().firstOrNull { node -> node.labels().any { it.startsWith(label) } && node.action() != null }
            ?: see("looks for $label").let { error("Nothing here is called $label") }

    /** A finger on the middle of what is written there. */
    fun touch(label: String) {
        val at = find(label).boundsInWindow.center
        drag(at.x, at.y, at.x, at.y)
    }

    fun drag(
        x: Float,
        y: Float,
        toX: Float,
        toY: Float = y,
    ) {
        val down = SystemClock.uptimeMillis()

        fun finger(
            action: Int,
            way: Float,
        ) {
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(down, now, action, x + (toX - x) * way, y + (toY - y) * way, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            player.root.dispatchTouchEvent(event)
            event.recycle()
            player.settle(1)
        }
        finger(MotionEvent.ACTION_DOWN, 0f)
        if (x != toX || y != toY) for (step in 1..20) finger(MotionEvent.ACTION_MOVE, step / 20f)
        player.settle(12)
        finger(MotionEvent.ACTION_UP, 1f)
        player.settle(3)
    }

    fun pullTheHead(way: Float) {
        val head = slider("Turn your head").boundsInWindow.center
        drag(head.x, head.y, head.x + way)
    }

    /** A plate is pulled by its edge. */
    fun pull(
        label: String,
        from: Float,
        to: Float,
    ) {
        val plate = slider(label).boundsInWindow
        drag(plate.left + 6 + (plate.width - 12) * from, plate.center.y, plate.left + 6 + (plate.width - 12) * to)
    }

    private fun slider(label: String) =
        player.nodes().first { SemanticsProperties.ProgressBarRangeInfo in it.config && label in it.labels() }

    val place: Double
        get() = slider(PLACE).config[SemanticsProperties.StateDescription].substringAfterLast(' ').toDouble()

    /** Drags the strip until the figures over the line say this second. */
    fun under(second: Double) {
        repeat(8) {
            val way = ((place - second) * 48).toFloat()
            if (abs(place - second) < 0.15) return
            val at = slider(PLACE).boundsInWindow.center
            drag(at.x, at.y, at.x + (way + sign(way) * 18f).coerceIn(-170f, 170f))
        }
        wonder("the strip does not stop where I want it: $second")
    }

    /** Lets it run until the glass says these words, and stops it as fast as a hand can. */
    fun playUntil(words: String) {
        touch("Play")
        player.advanceUntil(words) { shows(words) }
        wait(0.3)
        touch("Pause")
    }

    /** What a reader says of the sounds at this place. */
    val spoken: String
        get() =
            player
                .nodes()
                .first { SemanticsProperties.LiveRegion in it.config }
                .labels()
                .joinToString()

    /** The double tap of a reader: no finger ever has to find the place. */
    fun press(label: String) {
        check(find(label).action()?.invoke() == true)
        wait(0.5)
    }

    /** The swipe up or down with which a reader moves what can be moved. */
    fun swipe(
        label: String,
        up: Boolean,
    ) {
        val way = if (up) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val node = slider(label)
        val view = (node.root as ViewRootForTest).view
        check(view.accessibilityNodeProvider.performAction(node.id, way, null)) { "$label does not move" }
        wait(0.1)
    }

    /** Goes through the recording as a reader does, one swipe after the other, until it says these words. */
    fun swipeUntil(words: String): Boolean {
        while (place > 0.05) swipe(PLACE, false)
        repeat(30) {
            diary.appendText("    $place  $spoken\n".replace("\n", " / ").removeSuffix(" / ") + "\n")
            if (words in spoken) return true
            val before = place
            swipe(PLACE, true)
            if (place == before) return false
        }
        return false
    }

    private companion object {
        const val PLACE = "Place in the recording"
    }
}

internal fun BenchWalk.answerWithThePin(reply: String) {
    touch("Mark here")
    wait(0.6)
    see("marked")
    touch("This is it")
    answered(reply)
}

internal fun BenchWalk.answerFromTheLeft() {
    pullTheHead(-120f)
    wait(0.6)
    see("the head is turned")
    touch("From the left")
    answered("Then the other one holds the phone.")
}

internal fun BenchWalk.layTheBell() {
    see("the bell")
    touch("The big bell")
    wait(0.6)
    see("laid")
    touch("This is it: 16:")
    answered("An hour before it reached me.")
}

/** The one question that has no bench: the list, as in every title. */
internal fun BenchWalk.last() {
    player.reachDecision()
    wait(1.6)
    see("asked: who")
    touch("TAPE")
    wait(0.8)
    see("the list")
    touch("The one who was never in the mill")
    answered("That is what I think too.")
    player.reachDecision()
    wait(2.0)
    see("the end")
    assertEquals(SessionStatus.EPISODE_ENDED, player.state.status)
}
