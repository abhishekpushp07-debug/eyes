package studio.app

import android.media.AudioManager
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.director.DirectorMode
import studio.engine.session.CallState
import studio.engine.session.call
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A ring in the evening of the small title, on the smallest phone. */
@Suppress("MagicNumber") // Nothing yet, and half of the time.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = InterruptionApp::class, qualifiers = "w360dp-h568dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class P64RingTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun usualLetters() = theNameIsFree(USUAL)

    @Test
    fun largestLetters() = theNameIsFree(LARGEST)

    /** He has missed one call and the next one rings at once. A word about the first must not hide who it is now. */
    private fun theNameIsFree(letters: Float) {
        val before = RuntimeEnvironment.getFontScale()
        val covered = mutableSetOf<String>()
        var banners = 0
        RuntimeEnvironment.setFontScale(letters)
        try {
            walk(P64Road(P64Road.NEVER, P64Road.LIN, P64Road.NOT_NOW), inCall = { call ->
                if (call is CallState.Ringing && nodes().any { TOVE in it.labels() }) {
                    repeat(A_BANNER) {
                        pass()
                        val name = nodes().first { SemanticsProperties.Heading in it.config && TOVE in it.labels() }
                        for (banner in nodes().filter { SemanticsProperties.LiveRegion in it.config }) {
                            banners++
                            val both = banner.boundsInWindow.intersect(name.boundsInWindow)
                            if (both.width > EDGE && both.height > EDGE) covered += "${banner.labels()} over $TOVE"
                        }
                    }
                }
            })
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
        assertTrue(banners > 0, "No banner came, so this shows nothing")
        assertEquals(emptySet(), covered)
    }

    /** Somebody really calls him, and the phone ends the game meanwhile. The ring still leaves him time to look. */
    @Test
    fun aRingLeavesHimFiveSecondsAlsoWhenTheGameWasEndedMeanwhile() {
        var left = 0L
        walk(P64Road(P64Road.NEVER, P64Road.LIN, P64Road.PICK_UP), beforeAnswer = {
            val clock = { checkNotNull(state.director.deadline).remainingMs }
            if (state.call is CallState.Ringing && state.director.deadline != null) {
                advanceUntil("most of the ring") {
                    pass()
                    clock() < BACK_MS / 2
                }
                activity.getSystemService(AudioManager::class.java).mode = AudioManager.MODE_RINGTONE
                advanceUntil("on hold") { state.director.mode == DirectorMode.PAUSED }
                disturb(Disturbance.RECREATE) {}
                advanceUntil("the ring again") { state.director.deadline != null }
                left = clock()
            }
        })
        assertTrue(left in BACK_MS - A_SECOND..BACK_MS, "$left")
    }

    private fun walk(
        road: P64Road,
        inCall: SlicePlayer.(CallState) -> Unit = {},
        beforeAnswer: SlicePlayer.() -> Unit = {},
    ) = SlicePlayer(frames).use { player ->
        P64Walk(player, road, inCall = inCall, beforeAnswer = { player.beforeAnswer() }).walk()
    }

    private companion object {
        const val TOVE = "Tove"
        const val USUAL = 1f
        const val LARGEST = 2f
        const val EDGE = 1f
        const val BACK_MS = 5_000L
        const val A_SECOND = 1_000L

        /** Seven seconds: a banner stays for four. */
        const val A_BANNER = 20
    }
}
