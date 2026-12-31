package studio.apps.chat

import android.os.Bundle
import android.view.View.MeasureSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ChannelFixture.Companion.TOVE_CHAT
import studio.apps.chat.ChannelFixture.Companion.WAIT
import studio.apps.chat.composer.liveConversation
import studio.engine.director.Pace
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.ToolMemory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SENTENCES = "The spare key is under the third pot on the jetty. The dead lemon tree."
private const val HERE = "Send here to Tove"
private const val NARROW = 360
private const val LOW = 568
private const val LARGE = 2f

/** On a turned phone so many of the sentences stand there whole, and of so many some have to be moved there too. */
private const val FEW = 2
private const val MANY = 4
private const val PIXEL = 1f
private const val HALF = 2
private const val ORIGIN = 0

/** Somebody reads along, and his words are twice as long as the field. He has moved them to their end. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LongWordsPlaceTest {
    private val viewport = ChatViewport(NARROW, LOW, LARGE)
    private var words = ""
    private val phone = mutableStateOf(true)

    private fun page(
        many: Int = FEW,
        check: ComposeView.(MediaSession) -> Unit,
    ) = asked(many) { time, host -> withConversation(viewport, { remembered(host) }) { it.check(time) } }

    private fun asked(
        many: Int,
        check: (MediaSession, AppPluginHost) -> Unit,
    ) {
        words = List(many) { SENTENCES }.joinToString(" ")
        ChannelFixture(words = words, watched = true).run {
            asked(Pace.NORMAL).use { time -> check(time, InstalledChat(time.director, title, pack).host) }
        }
    }

    @Composable
    private fun remembered(host: AppPluginHost) {
        val memory = remember { ToolMemory() }
        memory.SavedWithTheActivity()
        CompositionLocalProvider(LocalToolMemory provides memory) { if (phone.value) conversation(host) }
    }

    @Composable
    private fun conversation(host: AppPluginHost) =
        StudioTheme(reduceMotion = true) { liveConversation(host, TOVE_CHAT) {} }

    private fun ComposeView.below(): Float = field(words).let { it.size.height - it.boundsInRoot.height - above(words) }

    /** Nothing of it lies below the field any more. */
    private fun ComposeView.atTheEnd(): Boolean = below() <= PIXEL && above(words) > PIXEL

    private fun ComposeView.toTheEnd() {
        drag(field(words).boundsInRoot.center, -field(words).size.height.toFloat())
        assertTrue(atTheEnd(), "${above(words)}")
    }

    private fun ComposeView.turn(
        width: Int,
        height: Int,
    ) {
        // The window itself has the new size, or its next frame would turn the phone back.
        layoutParams =
            layoutParams.also {
                it.width = width
                it.height = height
            }
        measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        layout(ORIGIN, ORIGIN, width, height)
        settleChat()
    }

    /** The library, the settings and an app that is taken up again all take the phone off the screen and put it back. */
    @Test
    fun heFindsHisPlaceAgainWhenThePhoneComesBack() =
        page { time ->
            val calm = disc(HERE)
            toTheEnd()
            phone.value = false
            settleChat()
            assertTrue(chatNodes().none { it.chatLabel() == HERE })
            phone.value = true
            settleChat()
            assertTrue(atTheEnd(), "he begins again at ${above(words)}")
            assertTrue(near(calm, disc(HERE)), "Send is calm")
            assertEquals(listOf(WAIT), time.said(TOVE_CHAT))
        }

    /** The phone needs the room, and he comes back hours later, perhaps with the phone turned. */
    @Test
    fun heFindsHisPlaceAgainWhenTheAppWasThrownOut() {
        for (back in listOf(viewport, ChatViewport(LOW, NARROW, LARGE))) {
            asked(MANY) { _, host ->
                val left = Bundle()
                // Drawn from one place in the source, as the app does: what is saved is named after it.
                val screen: @Composable () -> Unit = { remembered(host) }
                withRestorableConversation(viewport, save = left, content = screen) { it.toTheEnd() }
                withRestorableConversation(back, restore = left, content = screen) { view ->
                    assertTrue(view.atTheEnd(), "$back: he begins again at ${view.above(words)}")
                }
            }
        }
    }

    @Test
    fun heStillSeesTheEndWhenHeHasTurnedThePhone() = turnedAtTheEnd(FEW)

    @Test
    fun heStillSeesTheEndOfWordsThatHaveToBeMovedThereToo() = turnedAtTheEnd(MANY)

    private fun turnedAtTheEnd(many: Int) =
        page(many) { time ->
            val calm = disc(HERE)
            toTheEnd()
            turn(LOW, NARROW)
            assertTrue(below() <= PIXEL, "${below()} of the end are gone")
            assertTrue(near(calm, disc(HERE)), "Send is calm")
            turn(NARROW, LOW)
            assertTrue(atTheEnd(), "he begins again at ${above(words)}")
            assertTrue(near(calm, disc(HERE)), "Send is calm")
            assertEquals(listOf(WAIT), time.said(TOVE_CHAT))
        }

    /** However often he turns it, he does not wander off, and his finger still moves the words afterwards. */
    @Test
    fun inTheMiddleHeStaysInTheMiddle() =
        page(MANY) {
            drag(field(words).boundsInRoot.center, -field(words).size.height.toFloat() / HALF / HALF)
            val place = above(words)
            assertTrue(place > PIXEL && below() > PIXEL, "$place of ${place + below()}")
            repeat(MANY) {
                turn(LOW, NARROW)
                assertTrue(above(words) > PIXEL && below() > PIXEL, "${above(words)}, ${below()} below")
                turn(NARROW, LOW)
            }
            assertEquals(place, above(words), PIXEL)
            toTheEnd()
        }
}
