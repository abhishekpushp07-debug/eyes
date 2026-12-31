package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.app.StudioActivity
import studio.app.TestPacks
import studio.app.nodes
import studio.app.shows
import studio.app.tap
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.panel.PanelDay
import studio.panel.PanelDesk
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelNow
import studio.panel.PanelRecord
import studio.panel.PanelReply
import studio.panel.lineAt
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57Words
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Two answers, a question after them, a Back at the wrong moment and an app that is built anew. Broken by S15. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = PanelTwoAnswersTest.Answered::class,
    qualifiers = "w360dp-h568dp-mdpi",
)
internal class PanelTwoAnswersTest : PanelScreens() {
    class Answered : SealedApp() {
        val both by lazy {
            val key = EpisodeKey(MINI_ID, SeasonId("s1"), ONE)
            val start = assertNotNull(runBlocking { TestPacks().episode(key) }.getOrNull()).lineAt(ONE)
            listOf(FIRST, THEN).map { PanelReply(start, until = LAST_LINE, clock = "21:14", text = it) }
        }

        override fun replies() = both
    }

    /** What another start of the app would still have to tell him, read from the disk alone. */
    private fun unread(): List<String> {
        val build = (app as Answered).both
        val desk = PanelDesk(File(app.folder, MINI_ID.value), app.mini.mark, { null }) { PanelNow(PanelDay(ONE), 0) }
        return desk.replies(build).map { it.text }
    }

    private fun comesInOnce() =
        start { activity ->
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
        }

    private fun wasLost() =
        start { activity ->
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
            checkNotNull(activity.host).open(MINI_ID)
            saysItLostHim(activity)
        }

    private fun finishesAnEpisode() {
        val page = app.folder.walk().single { it.name == "page.jsonl" }
        val end = PanelRecord.Finished(PanelLine(ONE, ONE, ONE, ONE), PanelDay(ONE))
        page.appendText(checkNotNull(PanelFile.read(page.readText())?.lineFor(end)))
    }

    private fun back(activity: StudioActivity) {
        activity.onBackPressedDispatcher.onBackPressed()
        frames.step()
    }

    @Test
    fun oneBackPutsAwayOneAnswerAndTheOtherIsThereTomorrow() {
        wasLost()
        start { activity ->
            await { activity.shows(FIRST) }
            back(activity)
            await { activity.shows(THEN) }
            assertFalse(activity.shows(FIRST) || activity.inLibrary)
            await { unread() != listOf(FIRST, THEN) }
            assertEquals(listOf(THEN), unread())
        }
    }

    /** While his title is being read there is nothing on the screen, and a Back can fall into that moment. */
    @Test
    fun aBackBeforeTheAnswerIsOnTheScreenDoesNotPutItAway() {
        wasLost()
        start { activity ->
            var early = false
            repeat(SOME_FRAMES) {
                val waits = activity.onBackPressedDispatcher.hasEnabledCallbacks() && !activity.shows(FIRST)
                if (!early && waits &&
                    app.graph.panel
                        ?.steps
                        ?.now
                        ?.value is PanelStep.Answers
                ) {
                    back(activity)
                    early = true
                }
                Thread.sleep(1)
                frames.step()
            }
            assertTrue(early, "the answer stood there at once")
            assertEquals(listOf(FIRST, THEN), unread())
            await { activity.shows(FIRST) }
        }
    }

    @Test
    fun whatIsAnsweredComesBeforeWhatIsAsked() {
        wasLost()
        finishesAnEpisode()
        val asked = inTitle.text(P57AfterWords.AFTER_NEXT)
        start { activity ->
            await { activity.shows(FIRST) || activity.shows(asked) }
            assertTrue(activity.shows(FIRST))
            back(activity)
            await { activity.shows(THEN) }
            back(activity)
            await { activity.shows(asked) }
            activity.tap(inTitle.text(P57AfterWords.AFTER_SKIP))
            await { activity.inLibrary }
        }
    }

    /** On its side the phone is only 360 high. The way out is there too. */
    @Test
    @Config(qualifiers = "w568dp-h360dp-land-mdpi")
    fun onItsSideTheWayOutIsThereToo() {
        RuntimeEnvironment.setFontScale(LETTERS)
        wasLost()
        start { activity ->
            await { activity.shows(FIRST) }
            val read = inTitle.text(P57AfterWords.REPLY_READ)
            val out =
                activity
                    .nodes()
                    .single { node ->
                        node.config
                            .getOrNull(SemanticsProperties.Text)
                            .orEmpty()
                            .any { it.text == read }
                    }.boundsInRoot
            assertTrue(out.height >= TARGET && out.top >= 0f && out.bottom <= LOW, "$out")
        }
    }

    /** The page of the title lies under the question after an evening. What he cannot see must not change. */
    @Test
    fun backAtAQuestionChangesNothingBehindIt() {
        comesInOnce()
        val asked = inTitle.text(P57AfterWords.AFTER_NEXT)
        start { activity ->
            await { activity.inLibrary }
            val host = checkNotNull(activity.host)
            host.open(MINI_ID)
            seesTheRing(activity)
            finishesAnEpisode()
            host.exit { host.detail.value = MINI_ID }
            await { activity.shows(asked) && host.detail.value == MINI_ID }
            elapse(SECOND_MS)
            back(activity)
            elapse(SECOND_MS)
            assertFalse(activity.isFinishing)
            assertTrue(!activity.shows(asked) || host.detail.value == MINI_ID, "the page under the question went away")
        }
    }

    /** Back is no answer: the questions come another time. What he has written stays on his phone. */
    @Test
    fun backPutsTheQuestionsOffAndKeepsWhatHeWrote() {
        comesInOnce()
        finishesAnEpisode()
        val asked = inTitle.text(P57AfterWords.AFTER_NEXT)
        start { activity ->
            await { activity.shows(asked) }
            back(activity)
            await { activity.inLibrary }
            assertFalse(activity.isFinishing)
        }
        start { activity ->
            await { activity.shows(asked) }
            activity.tap(inTitle.text(P57AfterWords.AFTER_MAYBE))
            await { activity.shows(inTitle.text(P57AfterWords.AFTER_HARDEST)) }
            activity.tap(inTitle.text(P57AfterWords.AFTER_PACE))
            await { activity.shows(inTitle.text(P57AfterWords.AFTER_REMEMBER)) }
            val field = activity.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetText)?.action }
            assertTrue(field(AnnotatedString(WROTE)))
            back(activity)
            await { activity.inLibrary }
            await { app.folder.walk().any { it.name == "words.jsonl" && WROTE in it.readText() } }
        }
    }

    @Test
    fun whatHeWritesIsStillThereWhenHisLettersGrow() {
        comesInOnce()
        finishesAnEpisode()
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            await { owner.get().shows(inTitle.text(P57AfterWords.AFTER_NEXT)) }
            owner.get().tap(inTitle.text(P57AfterWords.AFTER_MAYBE))
            await { owner.get().shows(inTitle.text(P57AfterWords.AFTER_HARDEST)) }
            owner.get().tap(inTitle.text(P57AfterWords.AFTER_PACE))
            await { owner.get().shows(inTitle.text(P57AfterWords.AFTER_REMEMBER)) }
            val field =
                owner.get().nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetText)?.action }
            assertTrue(field(AnnotatedString(WROTE)))
            frames.step()
            owner.recreate()
            await { owner.get().shows(inTitle.text(P57AfterWords.AFTER_REMEMBER)) }
            val written =
                owner.get().nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.EditableText)?.text }
            assertEquals(listOf(WROTE), written.toList())
        }
    }

    private companion object {
        const val ONE = 1
        const val LAST_LINE = 10_000
        const val SOME_FRAMES = 300
        const val SECOND_MS = 1_000L
        const val LETTERS = 2f
        const val TARGET = 48f
        const val LOW = 360
        const val WROTE = "The letter under the stairs"
        const val THEN = "And this is the second thing."
        val FIRST = List(8) { "This is sentence $it of what the writer has to say." }.joinToString(" ")
    }
}
