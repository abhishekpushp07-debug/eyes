package studio.app.book3

import android.media.AudioManager
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.labels
import studio.engine.director.DirectorMode
import studio.engine.session.CallState
import studio.engine.session.call
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A friend really calls while Una is on the line in the story. The whole app as it is. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = CalledPhone::class, qualifiers = "w360dp-h568dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class RealCallWalkTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun sheIsOnHoldAndSaysHerSentenceAgain() =
        onTheLine {
            wait(A_WORD)
            phone(AudioManager.MODE_RINGTONE)
            see("on hold")
            assertEquals(DirectorMode.PAUSED, player.state.director.mode)
            // Her sentence is the place that speaks by itself, and it says so as well.
            assertEquals(TWICE, player.root.readAloud().count { it == HOLD }, "${player.root.readAloud()}")
            wait(HE_TALKS)
            assertTrue(player.speaking())
            phone(AudioManager.MODE_NORMAL)
            assertFalse(shows(HOLD))
            assertTrue(CalledPhone.ASKS in player.root.readAloud())
            assertEquals(DirectorMode.REVEALING, player.state.director.mode)
            // All of it, and not only the rest.
            wait(player.sentence() - A_WORD)
            assertTrue(player.speaking())
            player.advanceUntil("she has asked") { !player.speaking() }
        }

    /** While it rings he may decide to go on playing. */
    @Test
    fun whoeverTouchesTheGameIsBack() =
        onTheLine {
            phone(AudioManager.MODE_RINGTONE)
            assertTrue(shows(HOLD))
            // Her name does nothing: a finger anywhere on the glass is enough.
            val name =
                player
                    .nodes()
                    .first { "Una" in it.labels() }
                    .boundsInWindow.center
            drag(name.x, name.y, name.x, name.y)
            assertFalse(shows(HOLD))
            assertEquals(DirectorMode.REVEALING, player.state.director.mode)
            phone(AudioManager.MODE_IN_CALL)
            assertFalse(shows(HOLD), "It is the same call")
        }

    /** He has taken it, another app was in front, and he comes back while he still talks. */
    @Test
    fun whoeverComesBackIsBack() =
        onTheLine {
            phone(AudioManager.MODE_RINGTONE)
            player.owner.pause().stop()
            phone(AudioManager.MODE_IN_CALL)
            player.owner.start().resume()
            wait(A_WORD)
            assertFalse(shows(HOLD))
            assertEquals(DirectorMode.REVEALING, player.state.director.mode)
        }

    private fun onTheLine(play: BenchWalk.() -> Unit) =
        SlicePlayer(frames).use { player ->
            BenchWalk(player, "real-call").run {
                enter()
                var spoke = false
                // Nobody but this hook takes the call, and it must be in the middle of her sentence.
                player.progress = {
                    player.takesTheCall()
                    if (!spoke && player.speaking()) play().also { spoke = true }
                }
                player.reachDecision()
                assertTrue(spoke, "She never spoke")
            }
        }

    /** The phone's sound changes its mode, and whoever listens is told, as on a real phone. */
    private fun BenchWalk.phone(mode: Int) {
        player.activity.getSystemService(AudioManager::class.java).mode = mode
        wait(A_WORD)
    }

    private fun SlicePlayer.line() = state.call as? CallState.Connected

    private fun SlicePlayer.speaking() =
        line()?.speaking != null && state.director.mode in setOf(DirectorMode.REVEALING, DirectorMode.PAUSED)

    private fun SlicePlayer.sentence(): Double = line()?.overMs.let(::checkNotNull) / MILLIS

    private companion object {
        const val HOLD = "On hold"
        const val A_WORD = 0.8
        const val HE_TALKS = 30.0
        const val TWICE = 2
        const val MILLIS = 1_000.0
    }
}
