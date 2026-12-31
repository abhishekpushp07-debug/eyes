package studio.app.book3

import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.app.RootState
import studio.app.StudioActivity
import studio.app.shows
import studio.app.soloTitle
import studio.app.tap
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelRecord
import studio.platform.CrashGuard
import studio.platform.CrashReport
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57Words
import studio.testkit.FakeWallClock
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** An invited player comes in through the app itself, says that the story lost him, and comes back another time. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SealedApp::class, qualifiers = "w360dp-h720dp-mdpi")
internal class PanelScreensTest : PanelScreens() {
    @Test
    fun theDoorStandsBeforeTheLibraryAndOpensOnce() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val host = checkNotNull(activity.host)
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            assertFalse(activity.shows("Loading titles…"), "what lies behind the door is not read out")
            assertTrue(host.startup.value == null)
            comesIn(activity)
            await { host.startup.value != null }
            assertFalse(activity.shows(atDoor(P57Words.DOOR_HEAD)))
            assertTrue("\"counts\"" in pages)
            if (soloTitle == null) host.open(MINI_ID)
            await { host.state.value is RootState.InTitle }
            saysItLostHim(activity)
        }
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val host = checkNotNull(owner.get().host)
            await { host.startup.value != null }
            assertFalse(owner.get().shows(atDoor(P57Words.DOOR_HEAD)), "the door opens once")
        }
    }

    /** One tap, and Android ends the app within the same second. What lay on the disk then is all that is left. */
    @Test
    fun aTapInTheSecondInWhichTheAppEndsIsThereTomorrowAndTheRingSaysSo() {
        var left = emptyMap<File, ByteArray>()
        start { activity ->
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
            checkNotNull(activity.host).open(MINI_ID)
            seesTheRing(activity)
            assertEquals(inTitle.text(P57Words.LOST_READY), saysTheRing(activity))
            tapsTheRing(activity)
            assertFalse("\"lost\"" in pages, "he can still take it back")
            left = files()
        }
        app.folder.deleteRecursively()
        for ((file, bytes) in left) file.apply { parentFile?.mkdirs() }.writeBytes(bytes)

        start { activity ->
            await { activity.inLibrary }
            checkNotNull(activity.host).open(MINI_ID)
            seesTheRing(activity)
            await { "\"lost\"" in pages }
            await { saysTheRing(activity) == inTitle.text(P57Words.LOST_NOTED) }
            assertFalse(
                activity.shows(inTitle.text(P57Words.LOST_WHO)),
                "nothing lies over the story when he comes back",
            )
        }
        assertEquals(FIRST, Regex("\"lost\"").findAll(pages).count())
    }

    /** He is told the truth, makes some room as he was asked to, comes back, and it is noted without a second tap. */
    @Test
    fun aTapOnAFullPhoneIsNotCalledNotedUntilItIs() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
            checkNotNull(activity.host).open(MINI_ID)
            seesTheRing(activity)
            val drawer =
                files()
                    .keys
                    .first { it.name == "page.jsonl" }
                    .parentFile
                    .let(::checkNotNull)
            val aside = File(app.filesDir, "aside")
            assertTrue(drawer.renameTo(aside) && drawer.createNewFile())
            tapsTheRing(activity)
            await { activity.shows(inTitle.text(P57Words.LOST_FULL)) }
            assertEquals(inTitle.text(P57Words.LOST_READY), saysTheRing(activity))

            owner.pause().stop()
            assertTrue(drawer.delete() && aside.renameTo(drawer))
            owner.start().resume()
            seesTheRing(activity)
            await { "\"lost\"" in pages }
            await { saysTheRing(activity) == inTitle.text(P57Words.LOST_NOTED) }
        }
    }

    private fun files() =
        app.folder
            .walk()
            .filter(File::isFile)
            .associateWith(File::readBytes)

    @Test
    fun aFallLeavesThePlaceAndNothingThatTheProgramSaid() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            await { owner.get().shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(owner.get())
            await {
                owner
                    .get()
                    .host
                    ?.startup
                    ?.value != null
            }
        }
        app.graph.recovery.prompt.value = fall()
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val host = checkNotNull(owner.get().host)
            await { host.startup.value != null }
            host.open(MINI_ID)
            await { "\"broken\"" in pages }
            assertTrue("\"fell\"" in pages)
            val kept =
                app.folder
                    .walk()
                    .filter(File::isFile)
                    .joinToString("") { it.readText() }
            assertFalse(SENTENCE in kept || "Exception" in kept)
        }
    }

    @Test
    fun heIsAskedOnTheNextStartAndNeverAgain() {
        start { activity ->
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
        }
        finishAnEpisode()
        val asked = inTitle.text(P57AfterWords.AFTER_NEXT)
        start { activity ->
            await { activity.shows(asked) }
            assertFalse(activity.inLibrary, "the library waits")
            activity.tap(inTitle.text(P57AfterWords.AFTER_SKIP))
            await { activity.inLibrary }
            assertFalse(activity.shows(asked))
        }
        start { activity ->
            await { activity.inLibrary }
            assertFalse(activity.shows(asked), "nobody is asked twice")
        }
    }

    private fun finishAnEpisode() {
        val page = app.folder.walk().single { it.name == "page.jsonl" }
        val end = PanelRecord.Finished(PanelLine(FIRST, FIRST, FIRST, FIRST), PanelDay(FIRST))
        page.appendText(checkNotNull(PanelFile.read(page.readText())?.lineFor(end)))
    }

    private fun fall(): CrashReport =
        CrashGuard({ app.cacheDir }, FakeWallClock(), "test").run {
            enter(MINI_ID, FIRST)
            uncaughtException(Thread.currentThread(), IllegalStateException(SENTENCE))
            assertNotNull(takePrevious()).also { assertTrue("IllegalStateException" in it.debugText) }
        }

    private companion object {
        const val FIRST = 1
        const val SENTENCE = "The lake was never searched"
    }
}
