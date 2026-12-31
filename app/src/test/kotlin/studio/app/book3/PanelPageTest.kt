package studio.app.book3

import android.app.Activity
import android.content.Intent
import android.net.Uri
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.app.RootState
import studio.app.StudioActivity
import studio.app.shows
import studio.app.tap
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelPaper
import studio.panel.PanelRecord
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** His page, through the settings: a file for his own hand, and the way out. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SealedApp::class, qualifiers = "w411dp-h2400dp-mdpi")
internal class PanelPageTest : PanelScreens() {
    @Test
    fun heSavesHisPageAndLeavesWithoutATrace() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
            checkNotNull(activity.host).open(MINI_ID)
            await { activity.host?.state?.value is RootState.InTitle }
            saysItLostHim(activity)
            opensHisPage(activity)
            val known = assertNotNull(PanelFile.read(pages))
            assertTrue(known.records.any { it is PanelRecord.Lost })
            val today = PanelPaper(handed = PanelDay(LocalDate.now().toEpochDay().toInt()))
            assertEquals(
                known.copy(paper = today),
                PanelFile.read(saved(activity)),
                "without its day it calls nobody silent",
            )

            activity.tap(inTitle.text(P57PageWords.LEAVE_NAME))
            await { activity.shows(inTitle.text(P57PageWords.LEAVE_ASK)) }
            assertTrue(PAGE in names, "nothing is gone before he was asked")
            activity.tap(inTitle.text(P57PageWords.LEAVE_GO))
            await { activity.shows(inTitle.text(P57PageWords.GONE_HEAD)) }
            assertEquals(emptyList(), names)
            assertFalse(app.graph.store(MINI_ID).exists(), "the save is gone as well")

            activity.tap(inTitle.text(P57PageWords.PAGE_BACK))
            await { owner.get() !== activity && owner.get().shows(atDoor(P57Words.DOOR_HEAD)) }
            assertFalse(owner.get().inLibrary)
        }
    }

    private val names get() =
        app.folder
            .walk()
            .filter(File::isFile)
            .map { it.name }
            .toList()

    private fun opensHisPage(activity: StudioActivity) {
        checkNotNull(activity.host).settingsVisible.value = true
        await { activity.shows(words(P57PageWords.PAGE_HEAD)) }
        activity.tap(words(P57PageWords.PAGE_HEAD))
        await { activity.shows(inTitle.text(P57PageWords.PAGE_SAVE)) }
        assertTrue(activity.shows(inTitle.text(P57PageWords.PAGE_WRITTEN)))
    }

    /** The phone's own dialog, and what then lies at the place that he chose. */
    private fun saved(activity: StudioActivity): String {
        val place = Uri.parse("content://files/page")
        val file = ByteArrayOutputStream()
        shadowOf(activity.contentResolver).registerOutputStream(place, file)
        activity.tap(inTitle.text(P57PageWords.PAGE_SAVE))
        val phone = shadowOf(activity)
        await { phone.peekNextStartedActivityForResult() != null }
        val asked = phone.nextStartedActivityForResult.intent
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, asked.action)
        phone.receiveResult(asked, Activity.RESULT_OK, Intent().setData(place))
        await { file.toString().isNotEmpty() }
        return file.toString()
    }

    private companion object {
        const val PAGE = "page.jsonl"
    }
}
