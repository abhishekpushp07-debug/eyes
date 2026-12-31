package studio.ui.settings.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.LostWhy
import studio.panel.PanelLine
import studio.panel.PanelReply
import studio.script.model.seal.Invitation
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The cheapest phone with the largest letters, in his language. Everything the panel says can be reached there, is whole
 * and is read out by the phone's own reader. The pictures lie in `build/small-phone`, to be looked at.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
@Suppress("MagicNumber") // Fixed sample screens.
internal class SmallPhoneTest {
    private val at = PanelLine(season = 1, episode = 2, line = 40, edition = 1)

    @Test
    fun theDoor() {
        val letter = listOf(P57Words.DOOR_HEAD, P57Words.DOOR_PROMISE) + PanelKeys.doorLetter
        val yeses =
            listOf(P57Words.YES_PROMISE, P57Words.YES_COUNTS, P57Words.YES_COUNTS_RING, P57Words.YES_COUNTS_MORE) +
                P57Words.YES_COUNTS_ALIKE
        val code = listOf(P57Words.CODE_NAME, P57Words.CODE_PASTE, P57Words.DOOR_ENTER)
        val tried = { DoorState { _, _ -> false }.apply { runBlocking { knock() } } }
        for ((name, again) in mapOf("door" to P57Words.DOOR_KEY, "door-page" to P57Words.DOOR_PAGE)) {
            SmallPhone.everywhere(name, letter + again + yeses + code, tried) { DoorScreen("Title", it, again) {} }
        }
    }

    @Test
    fun theThreeQuestions() {
        fun from(card: Int) =
            AfterState(AfterQuestion.entries, { _, _ -> }) { _, _ -> }.apply {
                if (card > 0) choose(AfterAnswer.YES)
                if (card > 1) choose(AfterAnswer.PACE)
            }
        for ((card, question) in AfterQuestion.entries.withIndex().take(2)) {
            val answers = AfterAnswer.entries.filter { it.to == question }.map(PanelKeys::of)
            val said = answers + PanelKeys.of(question) + P57AfterWords.AFTER_SKIP
            SmallPhone.everywhere("after-$card", said, { from(card) }) { AfterEpisode(it) }
        }
        val own =
            listOf(P57AfterWords.AFTER_REMEMBER, P57AfterWords.WORDS_TICK, P57AfterWords.WORDS_STAY) +
                listOf(P57AfterWords.AFTER_DONE, P57AfterWords.AFTER_SKIP)
        val written = { from(2).apply { words.setTextAndPlaceCursorAtEnd(MANY_WORDS) } }
        SmallPhone.everywhere("after-2", own, written) { AfterEpisode(it) }
    }

    @Test
    fun theAnswerInTheNextBuild() {
        val reply = PanelReply(at, clock = "21:14", text = "The hint now says what the pin is for.")
        val said = listOf(P57AfterWords.REPLY_CHANGED, P57AfterWords.REPLY_READ)
        SmallPhone.everywhere(
            "reply",
            said,
            { ReplyState(listOf(reply)) {} },
        ) { over { Reply(it, Modifier.align(Alignment.Center)) } }
    }

    @Test
    fun hisPage() {
        val always =
            listOf(P57PageWords.PAGE_STAYS, P57Words.YES_PROMISE, P57Words.YES_COUNTS, P57Words.YES_COUNTS_RING) +
                listOf(
                    P57Words.YES_COUNTS_MORE,
                    P57Words.YES_COUNTS_ALIKE,
                    P57PageWords.YES_ROAD,
                    P57PageWords.YES_ROAD_MORE,
                ) +
                listOf(P57PageWords.PAGE_SAVE, P57PageWords.PAGE_SAVE_SEND, P57PageWords.PAGE_SAVE_MORE)
        val asking = listOf(P57PageWords.LEAVE_ASK, P57PageWords.LEAVE_STAY, P57PageWords.LEAVE_GO)
        val asked = { PageState(NoActions).apply { askToLeave() } }
        val own = listOf(P57PageWords.PAGE_WORDS, P57AfterWords.WORDS_TICK)
        SmallPhone.everywhere("page", always + asking + own, asked) { YourPage(SamplePage.full, it) {} }
        val gone = PanelKeys.gone + P57PageWords.GONE_HEAD + P57PageWords.PAGE_BACK
        SmallPhone.everywhere("gone", gone, { asked().apply { leave() } }) { YourPage(SamplePage.empty, it) {} }
    }

    @Test
    fun theRingAndItsReasons() {
        val ring = { LostMeState({ at }, { _, _ -> }) { _, _ -> } }
        SmallPhone.everywhere("ring", listOf(P57Words.LOST_NAME), ring) { over { LostMe(it) } }
        val under = LostWhy.entries.map(PanelKeys::of) + P57Words.LOST_ASK + P57Words.LOST_UNDO
        SmallPhone.everywhere(
            "ring-tapped",
            under + P57Words.LOST_NAME,
            { ring().apply { tap() } },
        ) { over { LostMe(it) } }
    }

    @Composable
    private fun over(content: @Composable BoxScope.() -> Unit) =
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            Text("21:14", Modifier.padding(horizontal = Studio.dimens.space8, vertical = Studio.dimens.space4))
            content()
        }

    /** He has gone down to the end of the answers, and the next question is read from its first word all the same. */
    @Test
    fun theNextQuestionBeginsAtItsTop() {
        val state = AfterState(AfterQuestion.entries, { _, _ -> }) { _, _ -> }.apply { choose(AfterAnswer.YES) }
        SmallPhone.open("hi", { AfterEpisode(state) }) {
            down()
            assertFalse(words(P57AfterWords.AFTER_HARDEST) in heard(), "the phone is too large for this test")
            state.choose(AfterAnswer.NOTHING)
            settle()
            assertTrue(words(P57AfterWords.AFTER_REMEMBER) in heard(), "${heard()}")
            // Half a sentence is read out too, so it has to be whole as well.
            val asked = stops(merged = false).single { words(P57AfterWords.AFTER_REMEMBER) in it.texts() }
            assertEquals(asked.size.height.toFloat(), asked.boundsInRoot.height, "its first line is out of sight")
        }
    }

    /** The answer is written by hand and may be long. Behind it waits the library, so the way out stays in sight. */
    @Test
    fun aLongAnswerIsReadToItsEndAndPutAway() {
        val long =
            PanelReply(at, clock = "21:14", text = List(MANY) { "Sentence $it says what we did." }.joinToString(" "))
        val state = ReplyState(listOf(long)) {}
        SmallPhone.open("hi", { over { Reply(state, Modifier.align(Alignment.Center)) } }) {
            save("reply-long-top")
            repeat(2) {
                val out = stops().single { it.isButton }.boundsInRoot
                assertTrue(out.height >= TARGET && out.bottom <= SmallPhone.HIGH && out.top >= 0f, "$out")
                down()
            }
            save("reply-long-end")
            val text = stops(merged = false).single { long.text in it.texts() }
            val end = text.positionInRoot.y + text.size.height
            val out = stops().single { it.isButton }
            assertTrue(end <= out.boundsInRoot.top + ROUNDED, "the last sentence stands under the button: $end")
            assertEquals(true, out.config[SemanticsActions.OnClick].action?.invoke())
            assertEquals(null, state.reply)
        }
    }

    /** The promise stands far above the button that asks for it. He taps, and what is missing comes to him. */
    @Test
    fun theDoorShowsHimWhyItStaysShut() {
        val code = Invitation.create(7, ByteArray(Invitation.RANDOM_BYTES) { it.toByte() }).shown
        val door = DoorState { _, _ -> true }.apply { write(code) }
        SmallPhone.open("hi-Latn", { DoorScreen("Title", door) {} }) {
            repeat(2) {
                down()
                assertFalse(
                    heard().any { words(P57Words.YES_PROMISE) in it },
                    "the phone is too large for this",
                )
                val enter = stops().single { words(P57Words.DOOR_ENTER) in it.texts() }
                assertEquals(true, enter.config[SemanticsActions.OnClick].action?.invoke())
                settle()
                val heard = heard()
                assertTrue(
                    words(P57Words.DOOR_PROMISE) in heard && heard.any { words(P57Words.YES_PROMISE) in it },
                    "$heard",
                )
            }
        }
    }

    private companion object {
        const val MANY_WORDS = "The letter under the stairs, and that nobody asked who had put it there."
        const val MANY = 20
        const val TARGET = 48f
        const val ROUNDED = 1f
    }
}
