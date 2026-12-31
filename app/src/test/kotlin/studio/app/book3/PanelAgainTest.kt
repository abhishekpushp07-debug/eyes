package studio.app.book3

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.app.RootState
import studio.app.StudioActivity
import studio.app.nodes
import studio.app.shows
import studio.app.tap
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelPaper
import studio.panel.PanelRecord
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The app is built anew in the middle of something: another font size, another language, a phone that is short of memory.
 * Turning the phone alone does not do that.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SealedApp::class, qualifiers = "w411dp-h2400dp-mdpi")
internal class PanelAgainTest : PanelScreens() {
    private val owner: ActivityController<StudioActivity> = Robolectric.buildActivity(StudioActivity::class.java)
    private val activity: StudioActivity get() = owner.get()
    private val place = Uri.parse("content://files/page")

    private fun evening(work: () -> Unit) = owner.setup().use { work() }

    private fun again() {
        owner.recreate()
        frames.step()
    }

    private fun insideTheStory() {
        await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
        comesIn(activity)
        await { activity.inLibrary }
        checkNotNull(activity.host).open(MINI_ID)
        await { activity.host?.state?.value is RootState.InTitle }
    }

    private fun opensHisPage() {
        checkNotNull(activity.host).settingsVisible.value = true
        await { activity.shows(words(P57PageWords.PAGE_HEAD)) }
        activity.tap(words(P57PageWords.PAGE_HEAD))
        await { activity.shows(inTitle.text(P57PageWords.PAGE_SAVE)) }
    }

    /** Doors, pages and saves are worked on by real threads. What must not happen has had its time after this. */
    private fun settles() =
        repeat(PATIENCE) {
            Thread.sleep(REAL_MS)
            elapse(REAL_MS)
        }

    private fun asksToLeave() {
        insideTheStory()
        opensHisPage()
        activity.tap(inTitle.text(P57PageWords.LEAVE_NAME))
        await { activity.shows(inTitle.text(P57PageWords.LEAVE_ASK)) }
    }

    private val seen get() =
        activity
            .nodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .joinToString(" | ") { it.text }

    private val left get() =
        app.folder
            .walk()
            .filter(File::isFile)
            .none()

    /** A key without a word is shown as the key itself, in angle brackets. */
    private fun everythingHasItsWords(where: String) =
        assertEquals(emptyList(), Regex("<[a-z0-9.]+>").findAll(seen).map { it.value }.toList(), where)

    @Test
    fun theDoorIsWrittenInWords() =
        evening {
            await {
                app.graph.panel
                    ?.steps
                    ?.now
                    ?.value != null
            }
            elapse(SECOND_MS)
            everythingHasItsWords("the door")
        }

    @Test
    fun theSettingsAndHisPageAreWrittenInWords() =
        evening {
            insideTheStory()
            checkNotNull(activity.host).settingsVisible.value = true
            settles()
            everythingHasItsWords("the settings in the story")
            app.graph.panel?.openPage(MINI_ID)
            await { activity.shows(inTitle.text(P57PageWords.PAGE_SAVE)) }
            everythingHasItsWords("his page")
        }

    @Test
    fun theSettingsOfTheLibraryAreWrittenInWords() =
        evening {
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
            everythingHasItsWords("the library")
            checkNotNull(activity.host).settingsVisible.value = true
            settles()
            everythingHasItsWords("the settings of the library")
        }

    @Test
    fun theLastScreenIsWrittenInWords() =
        evening {
            asksToLeave()
            activity.tap(inTitle.text(P57PageWords.LEAVE_GO))
            await { left }
            settles()
            everythingHasItsWords("the last screen")
            again()
            settles()
            everythingHasItsWords("the last screen after a new start")
        }

    @Test
    fun whatHeTypedAtTheDoorIsStillThere() =
        evening {
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            activity.tap(atDoor(P57Words.YES_PROMISE))
            val field = activity.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetText)?.action }
            assertTrue(field(AnnotatedString(app.mini.invitation.shown)))
            again()
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            activity.tap(atDoor(P57Words.DOOR_ENTER))
            await { activity.inLibrary }
        }

    @Test
    fun theFileOfTheDialogIsWrittenByTheNextStart() =
        evening {
            insideTheStory()
            opensHisPage()
            activity.tap(inTitle.text(P57PageWords.PAGE_SAVE))
            val phone = shadowOf(activity)
            await { phone.peekNextStartedActivityForResult() != null }
            val asked = phone.nextStartedActivityForResult
            // The process went, and with it the page that was open.
            app.graph.panel?.closePage()
            again()
            val file = ByteArrayOutputStream()
            shadowOf(activity.contentResolver).registerOutputStream(place, file)
            activity.activityResultRegistry.dispatchResult(
                asked.requestCode,
                Activity.RESULT_OK,
                Intent().setData(place),
            )
            await { file.toString().isNotEmpty() }
            val handed = assertNotNull(PanelFile.read(file.toString()))
            assertNotNull(handed.paper.handed)
            assertEquals(PanelFile.read(pages), handed.copy(paper = PanelPaper()))
        }

    private fun finishesAnEpisode() {
        val page = app.folder.walk().single { it.name == "page.jsonl" }
        val end = PanelRecord.Finished(PanelLine(ONE, ONE, ONE, ONE), PanelDay(ONE))
        page.appendText(checkNotNull(PanelFile.read(page.readText())?.lineFor(end)))
    }

    @Test
    fun noQuestionLiesOverHisPage() =
        evening {
            insideTheStory()
            finishesAnEpisode()
            opensHisPage()
            again()
            await { activity.host?.state?.value is RootState.InTitle }
            assertTrue(activity.shows(inTitle.text(P57PageWords.PAGE_SAVE)))
            assertFalse(activity.shows(inTitle.text(P57AfterWords.AFTER_NEXT)))
        }

    @Test
    fun backInTheLibraryHeIsAsked() =
        evening {
            insideTheStory()
            elapse(SECOND_MS)
            val asked = inTitle.text(P57AfterWords.AFTER_NEXT)
            val skip = inTitle.text(P57AfterWords.AFTER_SKIP)
            finishesAnEpisode()
            assertFalse(activity.shows(asked))
            checkNotNull(activity.host).exit()
            await { activity.shows(asked) }
            again()
            await { activity.shows(asked) }
            await {
                if (activity.shows(skip)) activity.tap(skip)
                activity.inLibrary
            }
        }

    private companion object {
        const val SECOND_MS = 1_000L
        const val ONE = 1
        const val REAL_MS = 10L
        const val PATIENCE = 300
    }
}
