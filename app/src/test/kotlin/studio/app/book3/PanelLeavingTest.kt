package studio.app.book3

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CompletableDeferred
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
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The app is built anew in the middle of something: another font size, another language, a phone that is short of memory.
 * Turning the phone alone does not do that.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SealedApp::class, qualifiers = "w411dp-h2400dp-mdpi")
@Suppress("MagicNumber") // Frames, counted.
internal class PanelLeavingTest : PanelScreens() {
    private val owner: ActivityController<StudioActivity> = Robolectric.buildActivity(StudioActivity::class.java)
    private val activity: StudioActivity get() = owner.get()

    private fun evening(work: () -> Unit) = owner.setup().use { work() }

    private fun again() {
        owner.recreate()
        frames.step()
    }

    /** Doors, pages and saves are worked on by real threads. What must not happen has had its time after this. */
    private fun settles() =
        repeat(PATIENCE) {
            Thread.sleep(REAL_MS)
            elapse(REAL_MS)
        }

    private fun inTheLibrary() {
        await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
        comesIn(activity)
        await { activity.inLibrary }
    }

    private fun insideTheStory() {
        inTheLibrary()
        checkNotNull(activity.host).open(MINI_ID)
        await { activity.host?.state?.value is RootState.InTitle }
    }

    private fun opensHisPage() {
        checkNotNull(activity.host).settingsVisible.value = true
        await { activity.shows(words(P57PageWords.PAGE_HEAD)) }
        activity.tap(words(P57PageWords.PAGE_HEAD))
        await { activity.shows(inTitle.text(P57PageWords.PAGE_SAVE)) }
    }

    private fun asksToLeave(from: () -> Unit = ::insideTheStory) {
        from()
        opensHisPage()
        activity.tap(inTitle.text(P57PageWords.LEAVE_NAME))
        await { activity.shows(inTitle.text(P57PageWords.LEAVE_ASK)) }
    }

    private val seen get() =
        activity
            .nodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .joinToString(" | ") { it.text }

    /** An app that was built anew cannot read the title any more. Its words then come from the seal. */
    private val readsThatItIsGone get() =
        listOf(inTitle.text(P57PageWords.GONE_HEAD), atDoor(P57PageWords.GONE_HEAD)).any(activity::shows)

    private val left get() =
        app.folder
            .walk()
            .filter(File::isFile)
            .none()

    @Test
    fun aPhoneWithoutAFileDialogSaysSo() =
        evening {
            insideTheStory()
            opensHisPage()
            shadowOf(app).checkActivities(true)
            activity.tap(inTitle.text(P57PageWords.PAGE_SAVE))
            elapse(SECOND_MS)
            assertTrue(activity.shows(inTitle.text(P57PageWords.PAGE_SAVE)), "the page is still there")
        }

    @Test
    fun noQuestionCoversTheEndingWhenTheAppIsBuiltAnew() =
        evening {
            insideTheStory()
            elapse(SECOND_MS)
            val page = app.folder.walk().single { it.name == "page.jsonl" }
            val end = PanelRecord.Finished(PanelLine(ONE, ONE, ONE, ONE), PanelDay(ONE))
            page.appendText(checkNotNull(PanelFile.read(page.readText())?.lineFor(end)))
            again()
            settles()
            assertFalse(activity.host?.state?.value is RootState.Hub, "he did not leave the story")
            assertNull(
                app.graph.panel
                    ?.steps
                    ?.now
                    ?.value,
                "he is still at the ending: $seen",
            )
        }

    private fun leavesWhile(
        steps: Int,
        times: Int = 1,
        from: () -> Unit = ::insideTheStory,
    ) = evening {
        asksToLeave(from)
        activity.tap(inTitle.text(P57PageWords.LEAVE_GO))
        repeat(times) {
            repeat(steps) { frames.step() }
            again()
        }
        settles()
        assertTrue(left, "files: ${app.folder.walk().filter(File::isFile).toList()}, the screen: $seen")
        assertFalse(activity.shows(inTitle.text(P57PageWords.LEAVE_STUCK)), seen)
        assertFalse(app.graph.store(MINI_ID).exists(), "the save is gone as well")
    }

    @Test
    fun leavingGoesOnAtOnce() = leavesWhile(0)

    @Test
    fun leavingGoesOnAfterOneFrame() = leavesWhile(1)

    @Test
    fun leavingGoesOnAfterThreeFrames() = leavesWhile(3)

    @Test
    fun leavingGoesOnWhenItIsBuiltAnewTwice() = leavesWhile(1, times = 2)

    @Test
    fun leavingFromTheLibraryGoesOnAtOnce() = leavesWhile(0, from = ::inTheLibrary)

    @Test
    fun leavingFromTheLibraryGoesOnAfterOneFrame() = leavesWhile(1, from = ::inTheLibrary)

    @Test
    fun whatTheOldAppStillWritesIsGoneAsWell() =
        evening {
            asksToLeave()
            activity.tap(inTitle.text(P57PageWords.LEAVE_GO))
            owner.recreate()
            val store = app.graph.store(MINI_ID)
            val lastMinute = checkNotNull(store.load().getOrNull())
            val writing = CompletableDeferred<Unit>()
            app.graph.closingHost = writing
            settles()
            assertFalse(readsThatItIsGone, "not before the old app is done: $seen")
            store.save(lastMinute)
            writing.complete(Unit)
            settles()
            assertTrue(readsThatItIsGone, seen)
            assertFalse(store.exists(), "the save is gone as well")
        }

    @Test
    fun theLastScreenIsNotCoveredByTheDoor() =
        evening {
            asksToLeave()
            activity.tap(inTitle.text(P57PageWords.LEAVE_GO))
            await { activity.shows(inTitle.text(P57PageWords.GONE_HEAD)) }
            again()
            settles()
            assertTrue(readsThatItIsGone, "he can still read it: $seen")
            assertFalse(activity.shows(atDoor(P57Words.DOOR_HEAD)), "the door lies over what he should read: $seen")
        }

    @Test
    fun whoeverComesBackAfterThatIsCountedAgain() =
        evening {
            asksToLeave()
            activity.tap(inTitle.text(P57PageWords.LEAVE_GO))
            await { activity.shows(inTitle.text(P57PageWords.GONE_HEAD)) }
            again()
            goesBackToTheDoor()
            comesIn(activity)
            await { activity.inLibrary }
            settles()
            assertTrue("\"counts\":1" in pages, "his yes is written: $pages")
        }

    @Test
    fun whoeverGoesBackWhileHeLeavesReadsThatItIsGoneAndThenStandsBeforeTheDoor() =
        evening {
            asksToLeave()
            activity.tap(inTitle.text(P57PageWords.LEAVE_GO))
            activity.onBackPressedDispatcher.onBackPressed()
            await { activity.shows(inTitle.text(P57PageWords.GONE_HEAD)) }
            assertTrue(left, seen)
            goesBackToTheDoor()
        }

    private fun goesBackToTheDoor() {
        await { readsThatItIsGone }
        activity.onBackPressedDispatcher.onBackPressed()
        await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
    }

    private companion object {
        const val SECOND_MS = 1_000L
        const val ONE = 1
        const val REAL_MS = 10L
        const val PATIENCE = 300
    }
}
