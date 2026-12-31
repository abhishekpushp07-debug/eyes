package studio.surfaces.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.words.P67Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.AfterTest
import kotlin.test.Test

/** The whole tool with a question, two nights and what the thumb needs, and the night as a list. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class NightToolShotsTest {
    private val story = LineStory()
    private val big = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)

    @AfterTest
    fun close() = story.close()

    @Test
    fun theListWithAHeldSilenceAndAHeldPair() {
        for (config in listOf(big, big.copy(dark = true), ShotConfig.PhoneTall)) {
            Shot.capture("night-list-silence", config) {
                val view = remember { NightView(NightSamples.clock).hold<NightRow.Bare>() }
                screen(config.dark) { nightList(view, Modifier.fillMaxSize().background(Studio.colors.surface0)) }
            }
            Shot.capture("night-list-pair", config) {
                val view = remember { NightView(NightSamples.split).hold<NightRow.Double>() }
                screen(config.dark) { nightList(view, Modifier.fillMaxSize().background(Studio.colors.surface0)) }
            }
        }
    }

    @Test
    fun theToolOnTheLineAndAsAList() {
        with(LineStory) { story.keep(YARD, DARK, SEEN, BOOK, RANG, TOLD) }
        for (config in listOf(ShotConfig.PhoneSmall, big.copy(dark = true))) {
            for ((name, list) in listOf("line" to false, "list" to true)) {
                Shot.capture("night-tool-$name", config) { asked(list, config.dark) }
            }
        }
        Shot.capture("night-tool-hindi", big) { asked(asList = false, dark = false, "hi") }
    }

    /** The slips lie at the foot, and the word lies over them until he touches the glass again. */
    @Test
    fun hisAnswerDidNotGoIn() {
        with(LineStory) { story.keep(SEEN, BOOK, RANG, TOLD) }
        for (config in listOf(ShotConfig.PhoneSmall, big.copy(dark = true))) {
            Shot.capture("night-tool-refused", config) {
                val book =
                    remember {
                        NightBook(story.frame.playback).also {
                            it.lay(story.board(), Words.of("en"))
                            it.view?.hold<NightRow.Double>()?.run {
                                elapsed = TOGETHER
                                // They lie there already, or the picture would hang on how many frames it was given.
                                peek.lie(marks.holding)
                            }
                            it.refusal = P67Words.PASSED
                        }
                    }
                screen(config.dark) { nightTool(book, question = null, NightDeeds()) }
            }
        }
    }

    @Test
    fun beforeHeHasKeptAnything() {
        for (config in listOf(ShotConfig.PhoneSmall, big.copy(dark = true))) {
            Shot.capture("night-tool-empty", config) { asked(asList = false, dark = config.dark) }
        }
    }

    /**
     * After a miss: the clock he forgot asks for itself, and the silence is still in his hand. Everything has fallen into
     * its place, or the picture would hang on how many frames the tests before it took.
     */
    @Composable
    private fun asked(
        asList: Boolean,
        dark: Boolean,
        language: String = "en",
    ) {
        val book =
            remember {
                NightBook(story.frame.playback).also { it.lay(story.board(), Words.of(language)) }
            }
        book.asList = asList
        book.view?.let { view ->
            if (view.marks.silence == null) view.hold<NightRow.Bare>()
            view.asks = setOf("book")
            view.elapsed = TOGETHER
        }
        val prompt = checkNotNull(story.frame.interaction).prompt
        screen(dark, language) { nightTool(book, NightQuestion(prompt), NightDeeds(give = {})) }
    }

    private inline fun <reified R : NightRow> NightView.hold(): NightView {
        marks.touch(plan.rows().first { it is R })
        marks.grown = SilenceMark.DONE
        return this
    }

    @Composable
    private fun screen(
        dark: Boolean,
        language: String = "en",
        content: @Composable () -> Unit,
    ) = StudioTheme(dark = dark, reduceMotion = true) {
        CompositionLocalProvider(LocalStudioLexicon provides remember { Words.of(language) }, content = content)
    }
}
