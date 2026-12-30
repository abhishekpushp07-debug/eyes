package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.DevicesFixture.Companion.LEAVE
import studio.apps.chat.info.DeviceRow
import studio.apps.chat.info.DevicesPage
import studio.apps.chat.info.Press
import studio.apps.chat.info.Shutting
import studio.apps.chat.info.devicesPage
import studio.script.model.Words
import studio.script.model.words.P53Words
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val OPTIONS = "More options"
private const val NEXT = 1
private const val PAGE = "Where your account is open"
private const val HERE = "This phone, active now"
private const val TABLET = "SM-T510, Norrby · last active 18:33"
private const val APP = "Halt, reads your texts · last active 18:33"
private const val LOG_OUT = "Log out, SM-T510"
private const val TAKE_BACK = "Take back, Halt"

@Suppress("MagicNumber") // Two sizes of type.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DevicesScreenTest {
    private fun DevicesFixture.play(check: ComposeView.(MediaSession) -> Unit) =
        evening().use { time ->
            val phone = InstalledChat(time.director, title, pack)
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            withConversation(content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(list, phone.host) }
            }) { view ->
                view.layoutChat()
                view.check(time)
            }
        }

    private fun SemanticsNode.label(): String =
        chatLabel() ?: config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

    private fun ComposeView.labels() = chatNodes().map { it.label() }.filter { it.isNotEmpty() }

    private fun ComposeView.button(label: String) =
        chatNodes().single { it.label() == label && it.config.getOrNull(SemanticsActions.OnClick) != null }

    private fun ComposeView.press(label: String) {
        assertTrue(button(label).config[SemanticsActions.OnClick].action?.invoke() == true)
        layoutChat()
    }

    private fun ComposeView.open() {
        press(OPTIONS)
        press(PAGE)
    }

    private fun ComposeView.settle(time: MediaSession) {
        time.advanceUntilIdle()
        layoutChat()
    }

    @Test
    fun theRowsStandInOrderAndEachSaysWhereAndWhen() {
        DevicesFixture().play {
            open()
            val place = "Third desk by the window"
            val laptop = "Laptop of the harbour office with a long name, $place · logged out · last active 18:13"
            assertEquals(
                listOf("Back", PAGE, HERE, laptop, TABLET, LOG_OUT, APP, TAKE_BACK, LEAVE).sorted(),
                labels().sorted(),
                "nothing else is said here",
            )
            val rows = listOf(HERE, laptop, TABLET, APP).map { row -> chatNodes().single { it.label() == row } }
            assertEquals(rows, rows.sortedBy { it.boundsInRoot.top })
        }
    }

    @Test
    fun oneTapAsksOnTheSamePlaceAndTheSecondShutsTheRow() {
        DevicesFixture().play { time ->
            open()
            val before = button(LOG_OUT).boundsInRoot
            val asked = time.director.state.value
            press(LOG_OUT)
            settle(time)
            assertEquals(asked, time.director.state.value, "one tap changes nothing")
            assertEquals(before, button("Tap again, SM-T510").boundsInRoot)
            press("Tap again, SM-T510")
            settle(time)
            assertTrue("SM-T510, Norrby · logged out · last active 18:33" in labels())
            assertTrue(HERE in labels(), "the page stays")
            assertFalse(labels().any { it.startsWith("Log out") || it.startsWith("Take back") || it == LEAVE })
            assertEquals(
                NEXT,
                time.director.state.value.interaction
                    ?.index,
            )
        }
    }

    @Test
    fun aTapOnAnotherRowStartsAgain() {
        DevicesFixture().play { time ->
            open()
            press(LOG_OUT)
            press(TAKE_BACK)
            assertTrue(LOG_OUT in labels())
            press("Tap again, Halt")
            settle(time)
            assertTrue("Halt, reads your texts · no longer allowed · last active 18:33" in labels())
            assertTrue(TABLET in labels())
        }
    }

    @Test
    fun leavingEverythingOpenIsAnAnswerAndClosesThePage() {
        DevicesFixture().play { time ->
            open()
            press(LEAVE)
            settle(time)
            assertFalse(PAGE in labels())
            assertEquals(
                NEXT,
                time.director.state.value.interaction
                    ?.index,
            )
            open()
            assertTrue(TABLET in labels() && APP in labels())
            assertFalse(LOG_OUT in labels() || LEAVE in labels(), "the story has its answer")
        }
    }

    @Test
    fun whoOnlyLooksHasNotAnswered() {
        DevicesFixture().play { time ->
            open()
            press("Back")
            assertFalse(PAGE in labels())
            open()
            (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            layoutChat()
            assertFalse(PAGE in labels())
            assertNotNull(time.director.state.value.interaction)
        }
    }

    /** A name of one word is never broken for the sake of the button. */
    @Test
    fun theButtonStandsBesideTheNameAndInLargeTypeBelowIt() {
        val words = Words.of("hi-Latn")
        val out = Press(words.text(P53Words.LOG_OUT), "out")
        val row =
            DeviceRow("SM-T510", "Norrby", shutting = Shutting(0, out, Press(words.text(P53Words.TAP_AGAIN), "sure")))
        for (scale in listOf(1f, 2f)) {
            withConversation(ChatViewport(scale = scale), {
                StudioTheme(reduceMotion = true) { devicesPage(DevicesPage(listOf(row), 0), words, {}, { _, _ -> }) }
            }) { view ->
                view.layoutChat()
                val name = view.chatNodes().single { "SM-T510" in it.label() }.boundsInRoot
                val button = view.button("out").boundsInRoot
                if (scale > 1f) {
                    assertTrue(button.top >= name.bottom, "$button below $name")
                } else {
                    assertTrue(button.left >= name.right && button.top < name.bottom, "$button beside $name")
                }
            }
        }
    }

    @Test
    fun aQuietEveningHasOneRowAndNoButton() {
        DevicesFixture(rules = emptyList(), asked = false).play {
            open()
            assertEquals(listOf("Back", PAGE, HERE).sorted(), labels().sorted())
        }
    }

    @Test
    fun aTitleThatNamesNoDeviceHasNoMenu() {
        DevicesFixture(names = emptyMap()).play {
            assertFalse(OPTIONS in labels())
        }
    }
}
