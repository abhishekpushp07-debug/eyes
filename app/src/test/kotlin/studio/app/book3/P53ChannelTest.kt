package studio.app.book3

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val QUESTION = "Tell Tove where the spare key is."
private const val WORDS = "The spare key is under the third pot on the jetty. The dead lemon tree."
private const val HOW = "How to tell it"
private const val ANOTHER = "Send another way, 2 more"
private const val ASKED = 5

/** The words lie in the composer, and from anywhere else the bar leads back to them. All of it in the real phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-notnight")
internal class P53ChannelTest {
    private fun asked(
        thread: String?,
        check: EveningPhone.() -> Unit,
    ) = EveningPhone("en").use { phone ->
        phone.until(ASKED)
        phone.show(thread, dark = false)
        phone.check()
    }

    private fun EveningPhone.wrote(thread: String) =
        state.view
            .items(OpContext.InThread(ThreadId(thread)))
            .any { ((it as? Item.Bubble)?.body as? Body.Text)?.text == WORDS }

    @Test
    fun inTheChatNothingStandsBetweenHimAndTheWords() =
        asked("chat") {
            assertTrue(said().any { WORDS in it }, "${said()}")
            assertFalse(QUESTION in said() || HOW in said())
            assertEquals(ASKED, state.interaction?.index)
            press("Send here to Tove")
            assertNotEquals(ASKED, state.interaction?.index)
            assertTrue(wrote("chat"))
        }

    @Test
    fun theOtherWayIsOneMoreTap() =
        asked("chat") {
            press(ANOTHER)
            press("Tove, Texts")
            assertNotEquals(ASKED, state.interaction?.index)
            assertTrue(wrote("sms"))
            assertFalse(wrote("chat"))
        }

    @Test
    fun fromElsewhereTheBarLeadsBack() =
        asked(null) {
            assertFalse(HOW in said(), "nothing opens by itself")
            press(QUESTION)
            press(HOW)
            assertTrue(said().any { "In person" in it }, "${said()}")
            assertEquals(ASKED, state.interaction?.index)
        }
}
