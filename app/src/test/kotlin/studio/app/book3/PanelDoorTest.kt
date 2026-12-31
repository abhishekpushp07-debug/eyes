package studio.app.book3

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.MINI_ID
import studio.app.StudioApp
import studio.panel.PanelReply
import studio.panel.PanelYes
import studio.platform.AssetPackSource
import studio.platform.seal.DoorKeys
import studio.platform.seal.TitleSeal
import studio.script.model.words.P57Words
import studio.testkit.TestDispatchers
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The seconds in which something goes wrong at the door. Nobody is ever inside without what he said about it. */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("MagicNumber") // Steps, counted.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class PanelDoorTest {
    private val app: Context = RuntimeEnvironment.getApplication()
    private val folder = File(app.noBackupFilesDir, "panel")
    private val doors = File(app.noBackupFilesDir, "doors")
    private val mini = SealedMini(app, PanelReply.write(emptyList()))
    private val yes = PanelYes(promise = 1, counts = 1)

    private val pages get() = folder.walk().filter { it.name == "page.jsonl" }.joinToString("") { it.readText() }

    private fun TestScope.host(packs: AssetPackSource) =
        PanelHost(packs, TestDispatchers(testScheduler).dispatchers, folder)

    /** Counts the steps of the work on the disk and does [then] before one of them. */
    private class Steps(
        private val io: CoroutineDispatcher,
    ) : CoroutineDispatcher() {
        var left = -1
        var then: () -> Unit = {}

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            if (left-- == 0) then()
            io.dispatch(context, block)
        }
    }

    @Test
    fun aScreenThatGoesAwayPartsNoKeyFromItsYes() =
        runTest {
            val usual = TestDispatchers(testScheduler).dispatchers
            var opened = 0
            for (step in 0..MOST_STEPS) {
                folder.deleteRecursively()
                val steps = Steps(usual.io[ContinuationInterceptor] as CoroutineDispatcher)
                val packs = mini.install(usual.copy(io = steps))
                val host = PanelHost(packs, usual.copy(io = steps), folder)
                val screen = backgroundScope.launch { host.knock(MINI_ID, mini.invitation, yes) }
                steps.then = { screen.cancel() }
                steps.left = step
                testScheduler.runCurrent()
                if (screen.isCancelled) opened += if (packs.lock(MINI_ID) == null) 1 else 0
                assertEquals(packs.lock(MINI_ID) == null, YES in pages, "gone at step $step")
                assertTrue(host.knock(MINI_ID, mini.invitation, yes), "his code is his code, gone at step $step")
                assertNotNull(packs.title(MINI_ID).getOrNull())
                assertTrue(YES in pages)
            }
            assertTrue(opened > 0, "no screen went away in the second in which the door opens")
        }

    @Test
    fun whoIsInsideWithoutAPromiseIsAskedForItAgain() =
        runTest {
            val packs = mini.install(TestDispatchers(testScheduler).dispatchers)
            assertTrue(packs.admit(MINI_ID, mini.invitation))
            val host = host(packs)
            val passed = backgroundScope.launch { host.pass() }
            testScheduler.runCurrent()
            val door = assertIs<PanelStep.Door>(host.steps.now.value)
            assertEquals(P57Words.DOOR_KEY, door.again, "he reads why he sees the door again")
            assertTrue(host.knock(MINI_ID, mini.invitation, yes))
            host.steps.done(door)
            testScheduler.runCurrent()
            assertTrue(passed.isCompleted)
            assertTrue("\"promise\":1" in pages)
        }

    @Test
    fun whoseFirstLineCannotBeReadIsToldSoAndAskedAgain() =
        runTest {
            val packs = mini.install(TestDispatchers(testScheduler).dispatchers)
            assertTrue(host(packs).knock(MINI_ID, mini.invitation, yes))
            val page = folder.walk().single { it.name == "page.jsonl" }
            val old = page.readText().drop(1)
            page.writeText(old)
            val host = host(packs)
            backgroundScope.launch { host.pass() }
            testScheduler.runCurrent()
            val door = assertIs<PanelStep.Door>(host.steps.now.value)
            assertEquals(P57Words.DOOR_PAGE, door.again, "he reads what became of his page")
            assertFalse(YES in pages, "his yes is not assumed")
            assertTrue(folder.walk().any { it.isFile && it.readText() == old }, "the old page is kept")
        }

    @Test
    fun anAppForEverybodyKeepsNothingOfATester() =
        runTest {
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            assertTrue(host(mini.install(dispatchers)).knock(MINI_ID, mini.invitation, yes))
            // The computer has no key store of a phone, so the kept key of the door is laid there by hand.
            File(doors, "${MINI_ID.value}/key").apply { parentFile?.mkdirs() }.writeText("closed")
            assertTrue(folder.exists())
            val open = AssetPackSource(app, dispatchers, release = false, seal = TitleSeal({ null }, DoorKeys(app)))
            val host = host(open)
            host.pass()
            testScheduler.runCurrent()
            assertNull(host.steps.now.value)
            assertFalse(folder.exists())
            assertFalse(doors.exists())
        }

    private companion object {
        const val MOST_STEPS = 8
        const val YES = "\"counts\":1"
    }
}
