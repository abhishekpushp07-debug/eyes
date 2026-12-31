package studio.ui.settings.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.PanelLine
import studio.panel.PanelReply
import studio.script.model.Words
import studio.script.model.words.P57AfterWords
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The answer and the three questions under a thumb, 360 x 568 and letters 2.0. Broken by S15. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
@Suppress("MagicNumber") // Fixed sample screens.
internal class AnswerTouchTest {
    private val at = PanelLine(season = 1, episode = 2, line = 40, edition = 1)

    private fun answer(
        clock: String,
        sentences: Int = 12,
    ) = PanelReply(at, clock = clock, text = List(sentences) { "Sentence $it says what we did." }.joinToString(" "))

    @Composable
    private fun card(state: ReplyState) {
        val ground = Modifier.fillMaxSize().background(Studio.colors.surface0)
        Box(ground.padding(Studio.dimens.space12), Alignment.Center) { Reply(state) }
    }

    /** He has read the first one to its end. The second one begins with its day and not in its middle. */
    @Test
    fun theNextAnswerBeginsAtItsTop() {
        val first = answer("21:14")
        val state = ReplyState(listOf(first, answer("22:00"))) {}
        SmallPhone.open("en", { card(state) }) {
            down()
            state.putAway(first)
            settle()
            val head = stops(merged = false).single { "Day 2, 22:00" in it.texts() }
            assertEquals(head.size.height.toFloat(), head.boundsInRoot.height, "its first line is out of sight")
        }
    }

    /** What the screen says about his own words has to be true in the moment in which he taps. */
    @Test
    fun withTheTickItSaysThatHisWordsGo() {
        val state = AfterState(listOf(AfterQuestion.REMEMBER), { _, _ -> }) { _, _ -> }
        SmallPhone.open("en", { AfterEpisode(state) }) {
            fun said() = stops(merged = false).flatMap { it.texts() }
            assertTrue(words(P57AfterWords.WORDS_STAY) in said())
            val tick = stops().single { it.isButton && words(P57AfterWords.WORDS_TICK) in it.texts() }
            assertEquals(true, tick.config[SemanticsActions.OnClick].action?.invoke())
            settle()
            assertTrue(state.ticked)
            assertTrue(words(P57AfterWords.WORDS_GO) in said() && words(P57AfterWords.WORDS_STAY) !in said())
        }
    }

    /** Another language needs twice the room. Whatever leads on stays whole and can be reached. */
    @Test
    fun wordsTwiceAsLongStillLetHimOn() {
        val long = Lexicon(Words.of("hi-Latn").snapshot().mapValues { (_, line) -> "$line $line" })

        fun look(
            name: String,
            out: String,
            screen: @Composable () -> Unit,
        ) = SmallPhone.open(
            "hi-Latn",
            { CompositionLocalProvider(LocalStudioLexicon provides long, screen) },
        ) {
            save("twice-$name-top")
            down()
            save("twice-$name-end")
            val button = stops().single { it.isButton && long.text(out) in it.texts() }
            val place = button.boundsInRoot
            assertTrue(place.height >= 48f && place.top >= 0f && place.bottom <= SmallPhone.HIGH, "$name: $place")
            assertEquals(button.size.height.toFloat(), place.height, "$name is cut")
        }
        look("reply", P57AfterWords.REPLY_READ) { card(ReplyState(listOf(answer("21:14", sentences = 1))) {}) }
        look("reply-long", P57AfterWords.REPLY_READ) { card(ReplyState(listOf(answer("21:14"))) {}) }
        for (question in AfterQuestion.entries) {
            val state = AfterState(AfterQuestion.entries, { _, _ -> }) { _, _ -> }
            if (question != AfterQuestion.NEXT_TONIGHT) state.choose(AfterAnswer.YES)
            if (question == AfterQuestion.REMEMBER) state.choose(AfterAnswer.PACE)
            state.words.setTextAndPlaceCursorAtEnd("The letter under the stairs. ".repeat(3).trim())
            look("after-${question.name.lowercase()}", P57AfterWords.AFTER_SKIP) { AfterEpisode(state) }
        }
    }
}
