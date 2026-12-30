package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.words.P52Words
import studio.script.model.words.P62Words
import studio.script.model.words.P68Words
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.shell.AnswerMiss
import studio.ui.phone.shell.LocalAnswerAgain
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.testkit.audit.readAloud
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals

/** A miss in a tool: the author's line, then the word of the tool, then the word for all of them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AnswerMissTest {
    private val english = Words.of("en")

    @Test
    fun aToolWithAWordOfItsOwnSaysThatWord() {
        assertEquals("Not this one. Try another.", missed("bench", english))
        val hinglish = Words.of("hi-Latn")
        assertEquals(hinglish.text(P62Words.MISS), missed("bench", hinglish))
    }

    @Test
    fun aToolWithoutOneSaysTheWordForAll() = assertEquals("No matches found.", missed("search", english))

    @Test
    fun theAuthorsLineWinsOverBoth() {
        for (tool in listOf("bench", "search")) assertEquals(OWN, missed(tool, english, OWN))
    }

    @Test
    fun aTitleMayChangeTheWordOfATool() {
        val title = Lexicon.layered(english, Lexicon(mapOf("tool.miss.bench" to OWN)))
        assertEquals(OWN, missed("bench", title))
    }

    /** Neither the author's line about a wrong answer nor the word of the tool: his answer was not wrong, it came too late. */
    @Test
    fun whoAnswersAQuestionThatIsOverHearsThatTheStoryHasGoneOn() {
        for (language in listOf("hi-Latn", "hi", "en")) {
            val words = Words.of(language)
            assertEquals(words.text(P52Words.ASKS_ELSE), missed("bench", words, OWN, late = true))
        }
    }

    /** The crate does stand there. "Nothing stood there" was a lie when he named it a second time (S07, 141 to 159). */
    @Test
    fun whoGivesTheSameWrongAnswerTwiceHearsThatHeHadHisReply() {
        for (language in listOf("hi-Latn", "hi", "en")) {
            val words = Words.of(language)
            assertEquals(words.text(P68Words.ANSWERED), missed("place", words, OWN, again = true))
        }
    }

    /** What stands on the glass, and what a reader finds there, after one answer with this [tool] that did not arrive. */
    private fun missed(
        tool: String,
        words: Lexicon,
        line: String? = null,
        late: Boolean = false,
        again: Boolean = false,
    ): String {
        var said = ""
        session(tool, line).use { time ->
            time.advance(NOW)
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.director.intent(Intent.Unlock())
            time.advanceUntilIdle()
            val feedback = AnswerMiss(time.director, null)
            var miss: (SessionState) -> Unit = {}
            var counted = 0
            withShell({
                StudioTheme(reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides words) {
                        feedback.Provide({ counted++ }) {
                            miss = if (again) checkNotNull(LocalAnswerAgain.current) else LocalAnswerMiss.current
                        }
                    }
                }
            }) { view ->
                if (late) feedback.movedOn() else miss(time.director.state.value)
                view.settleShell()
                said = view.shellText().single()
                assertEquals(listOf(said), view.readAloud())
                assertEquals(if (late) 0 else 1, counted, "a second one counts too")
            }
        }
        return said
    }

    private fun session(
        tool: String,
        line: String?,
    ): VirtualDirector<TitleSession, SessionState> {
        val story = NoticeProgram(listOf(Op.Enter(OpContext.InScene), Op.Ask(FIRST)), follow = false)
        val ask = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Where?", null, listOf(OptionDef("Here")))
        val direction = line?.let { mapOf("choice.1" to JsonObject(mapOf("missLine" to JsonPrimitive(it)))) }
        val episode = EpisodePack(story.episode.header, story.episode.ops, listOf(ask), direction = direction.orEmpty())
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, story.title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }

    private companion object {
        const val NOW = 0L
        const val FIRST = 0
        const val OWN = "Read the label once more."
    }
}
