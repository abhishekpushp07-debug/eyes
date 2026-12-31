package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import android.view.MotionEvent.ACTION_DOWN
import android.view.MotionEvent.ACTION_MOVE
import android.view.MotionEvent.ACTION_UP
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerWords
import studio.apps.chat.composer.TwoButtons
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.studioComposerStyle
import studio.apps.chat.composer.typedUntilTheSign
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SEND = "Send here to Tove"
private const val ANOTHER = "Send another way, 2 more"
private const val THIRD = "The spare key"
private const val LETTER_MS = 40L
private const val LONG = 150

/** From the edge of a button to its disc, past the gap and the inset. */
private const val DISC = 8f

/** The [words] of the composer as they are drawn. */
internal fun ComposeView.written(words: String): TextLayoutResult =
    mediaNodes().firstNotNullOf { node ->
        val laid = mutableListOf<TextLayoutResult>()
        val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
        if (read != null) assertTrue(read(laid))
        laid.firstOrNull { words in it.layoutInput.text.text }
    }

/** What is typed so far: everything that does not stand pale. */
internal fun TextLayoutResult.black(): String {
    val words = layoutInput.text
    return words.text.take(words.spanStyles.minOfOrNull { it.start } ?: words.length)
}

/** The colour of the button that says [label], beside its arrow. */
internal fun ComposeView.disc(label: String): Int {
    val place = chatNodes().single { it.chatLabel() == label }.boundsInRoot
    return captureChat().getPixel((place.left + DISC).toInt(), place.center.y.toInt())
}

/** The sign comes and goes while he has the words before him. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StoppedWordsTest {
    private val signed = mutableStateOf(false)
    private val sent = mutableListOf<String>()

    private fun page(
        still: Boolean = false,
        words: String = ChannelFixture.WORDS,
        viewport: ChatViewport = ChatViewport(),
        check: ComposeView.(MutableState<Boolean>) -> Unit,
    ) = withConversation(viewport, content = {
        StudioTheme(reduceMotion = still) {
            val said = if (signed.value) "Not sent yet: " else "Your message, "
            composer(
                typedUntilTheSign(words, signed.value, LETTER_MS),
                ComposerWords("", SEND, SEND) { said + it },
                studioComposerStyle(),
                TwoButtons({ sent.add(words) }, still, ANOTHER) {},
            )
        }
    }) { it.check(signed) }

    /** Both buttons and the words: where they stand and how large they are. */
    private fun ComposeView.places(words: String = ChannelFixture.WORDS) =
        chatNodes().filter { it.chatLabel() != null }.map { it.boundsInRoot } to written(words).size

    @Test
    fun whenTheSignComesTheWordsHeHasReadStayAndSendGrowsCalm() {
        for (still in listOf(false, true)) {
            signed.value = false
            page(still) {
                val before = places()
                val loud = disc(SEND)
                it.value = true
                settleChat(LONG)
                assertEquals(ChannelFixture.WORDS, written(ChannelFixture.WORDS).black())
                assertEquals(before, places(), "nothing moves")
                assertFalse(near(loud, disc(SEND)))
                it.value = false
                settleChat(LONG)
                assertTrue(near(loud, disc(SEND)))
            }
        }
    }

    @Test
    fun whenTheSignGoesTheyTypeOnToTheEnd() {
        for (still in listOf(false, true)) {
            signed.value = true
            page(still) {
                settleChat(LONG)
                val before = places()
                val calm = disc(SEND)
                assertEquals(THIRD, written(ChannelFixture.WORDS).black())
                it.value = false
                val seen =
                    List(LONG) {
                        settleChat(1)
                        assertEquals(before, places(), "nothing moves")
                        written(ChannelFixture.WORDS).black()
                    }
                assertEquals(seen.sortedBy { it.length }, seen)
                assertEquals(ChannelFixture.WORDS, seen.last())
                assertEquals(!still, seen.distinct().size > 2, "typed letter by letter, or there at once: $seen")
                assertFalse(near(calm, disc(SEND)), "now it is the one loud button")
            }
        }
    }

    /** His finger is down on Send. Whatever the sign does until it goes up, the words are sent. */
    @Test
    fun aTouchThatHasBegunIsNotLostWhenTheSignComesOrGoes() {
        for (stands in listOf(true, false)) {
            signed.value = stands
            sent.clear()
            page {
                settleChat(LONG)
                val button = chatNodes().single { it.chatLabel() == SEND }.boundsInRoot.center
                val down = SystemClock.uptimeMillis()

                fun touch(action: Int) {
                    val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, button.x, button.y, 0)
                    assertTrue(dispatchTouchEvent(event))
                    event.recycle()
                    settleChat(1)
                }
                touch(MotionEvent.ACTION_DOWN)
                it.value = !stands
                settleChat(2)
                touch(MotionEvent.ACTION_UP)
                assertEquals(listOf(ChannelFixture.WORDS), sent)
            }
        }
    }

    /** At the end of the word that is nearest to a third. One word alone is not cut in two, so none of it is typed. */
    @Test
    fun theyStopAtTheEndOfAWord() {
        signed.value = true
        val stops =
            mapOf(
                "The spare key is under the third pot on the jetty. The dead lemon tree." to "The spare key is under",
                "Third pot." to "Third",
                "Jetty." to "",
                "चाबी जेट्टी पर तीसरे गमले के नीचे है।" to "चाबी जेट्टी पर",
            )
        for ((words, typed) in stops) page(still = true, words) { assertEquals(typed, written(words).black()) }
    }

    /** The smallest phone and the largest letters: he can read what he would send, and both buttons are whole. */
    @Test
    fun atTheLargestLettersNothingIsCut() {
        signed.value = true
        val words = "The spare key is under the third pot on the jetty. The dead lemon tree."
        page(still = true, words, ChatViewport(height = 568, scale = 2f)) {
            val laid = written(words)
            assertFalse(laid.hasVisualOverflow)
            val field =
                mediaNodes().single { node ->
                    node.config.getOrNull(SemanticsActions.GetTextLayoutResult) !=
                        null
                }
            assertEquals(laid.size.height, field.boundsInRoot.height.toInt(), "all lines are on the glass")
            for (label in listOf(SEND, ANOTHER)) {
                val button = chatNodes().single { it.chatLabel() == label }
                assertTrue(button.size.width >= 48 && button.size.height >= 48)
                assertEquals(button.size.width, button.boundsInRoot.width.toInt())
            }
        }
    }

    /** More words than the smallest phone has room for. They begin at the first, and his finger brings him to the last. */
    @Test
    fun wordsThatAreTooLongBeginAtTheFirstAndCanAllBeRead() {
        signed.value = true
        val once = "The spare key is under the third pot on the jetty. The dead lemon tree."
        val words = "$once $once"
        page(still = true, words, ChatViewport(height = 568, scale = 2f)) {
            fun text() = mediaNodes().single { SemanticsActions.GetTextLayoutResult in it.config }
            val shown = text().boundsInRoot
            val all = written(words).size.height
            val buttons = places(words).first
            assertTrue(all > shown.height, "all of it is there at once: $shown")
            assertEquals(shown.top, text().positionInRoot.y, "the first line")
            val down = SystemClock.uptimeMillis()
            val way =
                listOf(
                    ACTION_DOWN to 0f,
                    ACTION_MOVE to 60f,
                    ACTION_MOVE to 200f,
                    ACTION_MOVE to 900f,
                    ACTION_UP to 900f,
                )
            for ((action, up) in way) {
                val y = shown.bottom - 1f - up
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, shown.center.x, y, 0)
                dispatchTouchEvent(event)
                event.recycle()
                settleChat(1)
            }
            settleChat(LONG)
            assertEquals(shown.bottom, text().positionInRoot.y + all, 1f, "the last line")
            assertEquals(buttons, places(words).first, "both buttons stay")
            assertTrue(sent.isEmpty(), "reading sends nothing")
        }
    }
}
