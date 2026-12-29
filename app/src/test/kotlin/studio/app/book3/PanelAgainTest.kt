package studio.app.book3

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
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
import studio.panel.PanelRecord
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import java.io.ByteArrayOutputStream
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
            assertEquals(PanelFile.read(pages), assertNotNull(PanelFile.read(file.toString())))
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
    }
}
