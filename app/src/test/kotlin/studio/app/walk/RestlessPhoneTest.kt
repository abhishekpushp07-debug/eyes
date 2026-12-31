package studio.app.walk

import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A phone lives on by itself: a banner goes, a page notes that he has seen something. Each of these is a new frame of the
 * session, and none may take the touch of a finger that is already down. Every question of the season is answered on such a
 * phone. If a touch is lost, it is noted, and he answers once more while the phone lies still.
 */
internal class RestlessPhoneTest : WalkCase() {
    internal class Rooms : WalkApp(TitleId("p68"))

    @Test fun `the practice title`() = nothingIsLost()

    @Config(application = Rooms::class)
    @Test
    fun `a room`() = nothingIsLost()

    private fun nothingIsLost() =
        stage { stage ->
            var restless = false
            var changes = NONE
            val lost = mutableListOf<String>()
            stage.finger.meanwhile = {
                if (restless) {
                    val session = stage.player.session
                    session.intent(Intent.Watch(session.state.value.playback, "seen ${changes++}"))
                }
            }

            fun answer(
                hand: Hand,
                glass: Glass,
                asked: Asked,
            ) {
                restless = true
                val fell = runCatching { hand.play(glass, asked) }.exceptionOrNull()
                repeat(FRAMES) { if (asked.waits) glass.pause(FRAME) }
                restless = false
                if (!asked.waits) return
                lost += "${asked.way}: ${fell?.message ?: "touched, and nothing was heard"}"
                if (runCatching { hand.play(glass, asked) }.isSuccess) return
                glass.back()
                hand.play(glass, asked)
            }
            val hands =
                Hands(
                    Hands.standard.all.map { hand ->
                        object : Hand by hand {
                            override fun play(
                                glass: Glass,
                                asked: Asked,
                            ) = answer(hand, glass, asked)
                        }
                    },
                )
            val end = runCatching { stage.play(stage.season(), hands) }.exceptionOrNull()
            assertEquals(emptyList(), lost + listOfNotNull(end?.message), "after $changes changes")
            assertTrue(changes > NONE, "the phone has lain still, so this proves nothing")
        }

    private companion object {
        const val NONE = 0
        const val FRAMES = 60
        const val FRAME = 16L
    }
}
