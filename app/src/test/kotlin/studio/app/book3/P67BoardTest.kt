package studio.app.book3

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.kernel.TitleId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The line behind the board, by somebody who did not build it. */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = QuietHoursApp::class,
    qualifiers = "w360dp-h640dp-mdpi",
)
internal class P67BoardTest {
    @get:Rule val frames = ActivityFrames()

    /** Of the messages in that chat only the one he touched lights up for a moment. */
    @Test
    fun theMessageHeTouchedIsMarkedInItsChat() =
        evening {
            listOf("Home", "Counter", "Evening Shift").forEach { go(it) }
            val said = nodes().last { SemanticsActions.OnLongClick in it.config && it.says(LAMPS) }
            check(said.config[SemanticsActions.OnLongClick].action?.invoke() == true)
            settle(STILL)
            go("Save as Evidence")
            toTheLine()
            go(LIST)
            go(LAMPS)
            press("open", checkNotNull(last("Open")))
            val pages =
                List(PAGES) {
                    settle(BETWEEN)
                    photograph()
                }
            settle(LONG)
            val still = photograph()
            val (mine, other) = listOf(LAMPS, "Front desk pe hoon").map { words -> row(words) }
            val lit = pages.any { !it.same(still, mine) && it.same(still, other) }
            assertTrue(lit, "Nothing says which message he came for")
        }

    /** A line of a paper opens at that line, and the line is the marked one. */
    @Test
    fun aKeptLineOfAPaperOpensAtThatLine() =
        evening {
            listOf("Home", "Files", "Wet receipt", STAMP).forEach { go(it) }
            go("Save as evidence")
            toTheLine()
            go(LIST)
            go("Mill Road, Wet receipt")
            go("Open")
            assertTrue(offers(AS_KEPT) == null, "The line still lies there: ${seen()}")
            val marked = nodes().filter { it.config.getOrNull(SemanticsProperties.Selected) == true }
            assertEquals(listOf(true), marked.map { it.says(STAMP) }, "${marked.map { it.labels() }}")
            goBack()
            assertTrue(offers(AS_KEPT) != null)
        }

    /** Every way of the board and its line lies where a finger can press it. */
    @Test
    @Config(qualifiers = "w360dp-h568dp-mdpi")
    fun everyButtonIsUnderHisThumbOnASmallPhoneWithLargeLetters() {
        RuntimeEnvironment.setFontScale(LARGE)
        evening(finger = true) {
            keepRows()
            toTheLine()
            go(LIST)
            go(RIGHT)
            photo("small-list", PHOTOS)
            go("Gate register, 14 March")
            photo("small-held", PHOTOS)
            go("Open")
            photo("small-open", PHOTOS)
            assertTrue(nodes().any { it.isMarked("umbrella") }, "${seen()}")
            go("Back")
            go("Line")
            go(AS_KEPT)
            assertTrue(offers(LAY_OUT) != null, "${seen()}")
        }
    }

    private fun evening(
        finger: Boolean = false,
        walk: SlicePlayer.() -> Unit,
    ) = SlicePlayer(frames, finger).use { player ->
        player.boot(TitleId("p67"))
        player.rest()
        player.until(QUESTION)
        player.walk()
    }

    private fun SemanticsNode.says(words: String) = labels().any { words in it }

    private fun SemanticsNode.isMarked(words: String): Boolean =
        config.getOrNull(SemanticsProperties.Selected) == true && says(words)

    private fun SlicePlayer.last(words: String) = nodes().lastOrNull { it.says(words) && it.action() != null }

    /** Pulls the page until a thumb can reach what says [words]. */
    private fun SlicePlayer.go(words: String) {
        val room = activity.window.decorView.height
        repeat(PULLS) {
            val spot = last(words)?.boundsInWindow
            if (spot == null || spot.isEmpty || spot.center.y !in TOP..room.toFloat()) pull()
        }
        press(words, checkNotNull(last(words)) { "No \"$words\" in ${seen()}" })
        settle(STILL)
    }

    private fun SlicePlayer.pull() {
        val page = nodes().lastOrNull { SemanticsActions.ScrollBy in it.config } ?: return
        check(page.config[SemanticsActions.ScrollBy].action?.invoke(TOP, PULL) == true)
        settle(STILL)
    }

    private fun SlicePlayer.keepRows() {
        for ((paper, row) in listOf("Loan ledger" to "20:24", "Gate register" to "20:31")) {
            listOf("Home", "Files", paper, row, "Keep").forEach { go(it) }
        }
    }

    private fun SlicePlayer.toTheLine() = listOf("Home", "Kept", LAY_OUT).forEach { go(it) }

    private fun SlicePlayer.goBack() {
        activity.onBackPressedDispatcher.onBackPressed()
        settle(STILL)
    }

    private fun SlicePlayer.row(words: String): Rect = nodes().last { it.says(words) }.boundsInWindow

    private fun Bitmap.same(
        other: Bitmap,
        at: Rect,
    ): Boolean {
        val (x, y) = at.left.toInt() to at.top.toInt()
        val (wide, high) = at.width.toInt() to at.height.toInt()
        val (one, two) = listOf(this, other).map { Bitmap.createBitmap(it, x, y, wide, high) }
        return one.sameAs(two)
    }

    private companion object {
        const val QUESTION = "For how long can nobody speak for Tarun?"
        const val LAY_OUT = "Lay out by time"
        const val AS_KEPT = "As I had it"
        const val LIST = "List"
        const val RIGHT = "Gate register, Set it right"
        const val LAMPS = "Reading room lamps are off"
        const val STAMP = "14 Mar 2028   20:34"
        const val PHOTOS = "phase-67-board"
        const val LARGE = 2f
        const val TOP = 0f
        const val PULLS = 12
        const val PULL = 160f
        const val PAGES = 16
        const val BETWEEN = 8
        const val LONG = 200
    }
}
