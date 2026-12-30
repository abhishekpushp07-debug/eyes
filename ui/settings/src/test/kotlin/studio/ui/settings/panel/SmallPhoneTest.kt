package studio.ui.settings.panel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View.MeasureSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.LostWhy
import studio.panel.PanelLine
import studio.panel.PanelReply
import studio.script.model.Words
import studio.script.model.seal.Invitation
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.audit.JourneyAudit
import studio.ui.testkit.audit.readAloud
import java.io.File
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
internal class SmallPhoneTest {
    private val at = PanelLine(season = 1, episode = 2, line = 40, edition = 1)

    @Test
    fun theDoor() {
        val letter = listOf(P57Words.DOOR_HEAD, P57Words.DOOR_KEY, P57Words.DOOR_PROMISE) + PanelKeys.doorLetter
        val yeses = listOf(P57Words.YES_PROMISE, P57Words.YES_COUNTS, P57Words.YES_COUNTS_RING, P57Words.YES_COUNTS_MORE)
        val code = listOf(P57Words.CODE_NAME, P57Words.CODE_PASTE, P57Words.DOOR_ENTER)
        val tried = { DoorState { _, _ -> false }.apply { runBlocking { knock() } } }
        everywhere("door", letter + yeses + code, tried) { DoorScreen("Title", it, keyLost = true) {} }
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
            everywhere("after-$card", said, { from(card) }) { AfterEpisode(it) }
        }
        val own =
            listOf(P57AfterWords.AFTER_REMEMBER, P57AfterWords.WORDS_TICK, P57AfterWords.WORDS_STAY) +
                listOf(P57AfterWords.AFTER_DONE, P57AfterWords.AFTER_SKIP)
        val written = { from(2).apply { words.setTextAndPlaceCursorAtEnd(MANY_WORDS) } }
        everywhere("after-2", own, written) { AfterEpisode(it) }
    }

    @Test
    fun theAnswerInTheNextBuild() {
        val reply = PanelReply(at, clock = "21:14", text = "The hint now says what the pin is for.")
        val said = listOf(P57AfterWords.REPLY_CHANGED, P57AfterWords.REPLY_READ)
        everywhere("reply", said, { ReplyState(listOf(reply)) {} }) { over { Reply(it, Modifier.align(Alignment.Center)) } }
    }

    @Test
    fun hisPage() {
        val always =
            listOf(P57PageWords.PAGE_STAYS, P57Words.YES_PROMISE, P57Words.YES_COUNTS, P57Words.YES_COUNTS_RING) +
                listOf(P57Words.YES_COUNTS_MORE, P57PageWords.YES_ROAD, P57PageWords.YES_ROAD_MORE) +
                listOf(P57PageWords.PAGE_SAVE, P57PageWords.PAGE_SAVE_SEND, P57PageWords.PAGE_SAVE_MORE)
        val asking = listOf(P57PageWords.LEAVE_ASK, P57PageWords.LEAVE_STAY, P57PageWords.LEAVE_GO)
        val asked = { PageState(NoActions).apply { askToLeave() } }
        val own = listOf(P57PageWords.PAGE_WORDS, P57AfterWords.WORDS_TICK)
        everywhere("page", always + asking + own, asked) { YourPage(SamplePage.full, it) {} }
        val gone = PanelKeys.gone + P57PageWords.GONE_HEAD + P57PageWords.PAGE_BACK
        everywhere("gone", gone, { asked().apply { leave() } }) { YourPage(SamplePage.empty, it) {} }
    }

    @Test
    fun theRingAndItsReasons() {
        val ring = { LostMeState({ at }) { _, _ -> } }
        everywhere("ring", listOf(P57Words.LOST_NAME), ring) { over { LostMe(it) } }
        val under = LostWhy.entries.map(PanelKeys::of) + P57Words.LOST_ASK + P57Words.LOST_UNDO
        everywhere("ring-tapped", under + P57Words.LOST_NAME, { ring().apply { tap() } }) { over { LostMe(it) } }
    }

    @Composable
    private fun over(content: @Composable BoxScope.() -> Unit) =
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            Text("21:14", Modifier.padding(horizontal = Studio.dimens.space8, vertical = Studio.dimens.space4))
            content()
        }

    /** He has gone down to the last answer. The next question is read from its first word all the same. */
    @Test
    fun theNextQuestionBeginsAtItsTop() {
        val state = AfterState(AfterQuestion.entries, { _, _ -> }) { _, _ -> }.apply { choose(AfterAnswer.YES) }
        onPhone("hi", { AfterEpisode(state) }) { view ->
            down(view)
            assertFalse(words(P57AfterWords.AFTER_HARDEST) in view.readAloud(), "the phone is too large for this test")
            state.choose(AfterAnswer.NOTHING)
            settle(view)
            assertTrue(words(P57AfterWords.AFTER_REMEMBER) in view.readAloud(), "${view.readAloud()}")
        }
    }

    /** The answer is written by hand and may be long. Behind it waits the library, so the way out stays in sight. */
    @Test
    fun aLongAnswerIsReadToItsEndAndPutAway() {
        val long = PanelReply(at, clock = "21:14", text = List(MANY) { "Sentence $it says what we did." }.joinToString(" "))
        val state = ReplyState(listOf(long)) {}
        onPhone("hi", { over { Reply(state, Modifier.align(Alignment.Center)) } }) { view ->
            view.save("reply-long-top")
            repeat(2) {
                val out = view.stops().single { it.isButton }.boundsInRoot
                assertTrue(out.height >= TARGET && out.bottom <= HIGH && out.top >= 0f, "$out")
                down(view)
            }
            view.save("reply-long-end")
            val text = view.root().getAllSemanticsNodes(mergingEnabled = false).single { long.text in it.texts() }
            val end = text.positionInRoot.y + text.size.height
            val out = view.stops().single { it.isButton }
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
        onPhone("hi-Latn", { DoorScreen("Title", door) {} }) { view ->
            repeat(2) {
                down(view)
                assertFalse(view.readAloud().any { words(P57Words.YES_PROMISE) in it }, "the phone is too large for this")
                val enter = view.stops().single { words(P57Words.DOOR_ENTER) in it.texts() }
                assertEquals(true, enter.config[SemanticsActions.OnClick].action?.invoke())
                settle(view)
                val heard = view.readAloud()
                assertTrue(words(P57Words.DOOR_PROMISE) in heard && heard.any { words(P57Words.YES_PROMISE) in it }, "$heard")
            }
        }
    }

    private inner class Phone(
        private val frames: ViewFrames,
        private val lexicon: Lexicon,
    ) {
        fun words(key: String) = lexicon.text(key)

        fun settle(view: ComposeView) =
            repeat(2) {
                frames.advance(SETTLED_MS)
                view.fill()
            }

        /** To the end of the page. */
        fun down(view: ComposeView) {
            var turns = 0
            while (turns++ < MOST_PAGES && view.goesOn()) settle(view)
        }
    }

    private fun onPhone(
        tag: String,
        screen: @Composable () -> Unit,
        play: Phone.(ComposeView) -> Unit,
    ) {
        RuntimeEnvironment.setFontScale(LARGEST)
        val words = Words.of(tag)
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                StudioTheme(dark = true) { CompositionLocalProvider(LocalStudioLexicon provides words, screen) }
            }
            val phone = Phone(frames, words)
            phone.settle(view)
            phone.play(view)
        }
    }

    /** Opens the [screen] in each language and goes down to its end. [said] are the words that have to be heard. */
    private fun <S> everywhere(
        name: String,
        said: List<String>,
        begin: () -> S,
        screen: @Composable (S) -> Unit,
    ) {
        RuntimeEnvironment.setFontScale(LARGEST)
        for (tag in listOf("hi-Latn", "hi", "en")) {
            val words = Words.of(tag)
            val audit = JourneyAudit(setOf(name), LARGEST)
            val heard = mutableSetOf<String>()
            val state = begin()
            val frames = ViewFrames()
            frames.mount { view ->
                view.setContent {
                    StudioTheme(dark = true) { CompositionLocalProvider(LocalStudioLexicon provides words) { screen(state) } }
                }
                var pages = 0
                do {
                    frames.advance(SETTLED_MS)
                    view.fill()
                    audit.observe(name, view, dark = true)
                    heard += view.readAloud()
                    view.save("$name-$tag-${pages++}")
                } while (pages < MOST_PAGES && view.goesOn())
            }
            audit.verify(emptyMap())
            val silent = said.map { words.text(it) }.filter { text -> heard.none { text in it } }
            assertEquals(emptyList(), silent, "$name $tag: $heard")
        }
    }

    private fun ComposeView.stops() = root().getAllSemanticsNodes(mergingEnabled = true)

    private fun ComposeView.root() = (getChildAt(0) as RootForTest).semanticsOwner

    private fun ComposeView.fill() {
        measure(
            MeasureSpec.makeMeasureSpec(WIDE, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HIGH, MeasureSpec.EXACTLY),
        )
        layout(0, 0, WIDE, HIGH)
    }

    /** One screen further down, as a thumb does it, or false at the end of the page. */
    private fun ComposeView.goesOn(): Boolean {
        val page = stops().firstOrNull { SemanticsActions.ScrollBy in it.config } ?: return false
        if (page.far() >= page.end()) return false
        return page.config[SemanticsActions.ScrollBy].action?.invoke(0f, A_THUMB) == true
    }

    private fun SemanticsNode.far() = config[SemanticsProperties.VerticalScrollAxisRange].value()

    private fun SemanticsNode.end() = config[SemanticsProperties.VerticalScrollAxisRange].maxValue()

    private fun ComposeView.save(name: String) {
        val picture = Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
        val file = File("build/small-phone/$name.png").also { it.parentFile?.mkdirs() }
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, WHOLE, it) }
    }

    private companion object {
        const val LARGEST = 2f
        const val MANY_WORDS = "The letter under the stairs, and that nobody asked who had put it there."
        const val WIDE = 360
        const val HIGH = 568
        const val A_THUMB = 380f
        const val SETTLED_MS = 1_000L
        const val MOST_PAGES = 12
        const val WHOLE = 100
        const val MANY = 20
        const val TARGET = 48f
        const val ROUNDED = 1f
    }
}
