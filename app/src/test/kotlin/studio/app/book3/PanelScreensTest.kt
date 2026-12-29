package studio.app.book3

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.AppGraph
import studio.app.FrameApp
import studio.app.GraphPorts
import studio.app.MINI_ID
import studio.app.RootState
import studio.app.StudioActivity
import studio.app.TestGraph
import studio.app.nodes
import studio.app.shows
import studio.app.soloTitle
import studio.app.tap
import studio.app.titleLexicon
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelRecord
import studio.panel.PanelReply
import studio.platform.CrashGuard
import studio.platform.CrashReport
import studio.script.model.Lexicons
import studio.script.model.Words
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57Words
import studio.testkit.FakeWallClock
import java.io.File
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** An invited player comes in through the app itself, says that the story lost him, and comes back another time. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SealedApp::class, qualifiers = "w360dp-h720dp-mdpi")
internal class PanelScreensTest {
    @get:Rule
    val frames = ActivityFrames()
    private val app get() = RuntimeEnvironment.getApplication() as SealedApp
    private val pages
        get() =
            app.folder
                .walk()
                .filter { it.name == "page.jsonl" }
                .joinToString("") { it.readText() }

    /** Behind the door the panel speaks the language of the title. */
    private val inTitle by lazy {
        val title = runBlocking { app.graph.packs.title(MINI_ID) }.getOrNull()
        titleLexicon(title?.lexicon, Words.of(title?.manifest?.locale))
    }

    @Test
    fun theDoorStandsBeforeTheLibraryAndOpensOnce() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val host = checkNotNull(activity.host)
            await { activity.shows(words(P57Words.DOOR_HEAD)) }
            assertFalse(activity.shows("Loading titles…"), "what lies behind the door is not read out")
            assertTrue(host.startup.value == null)
            comesIn(activity)
            await { host.startup.value != null }
            assertFalse(activity.shows(words(P57Words.DOOR_HEAD)))
            assertTrue("\"counts\"" in pages)
            if (soloTitle == null) host.open(MINI_ID)
            await { host.state.value is RootState.InTitle }
            saysItLostHim(activity)
        }
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val host = checkNotNull(owner.get().host)
            await { host.startup.value != null }
            assertFalse(owner.get().shows(words(P57Words.DOOR_HEAD)), "the door opens once")
        }
    }

    @Test
    fun aFallLeavesThePlaceAndNothingThatTheProgramSaid() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            await { owner.get().shows(words(P57Words.DOOR_HEAD)) }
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
            await { activity.shows(words(P57Words.DOOR_HEAD)) }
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

    private val StudioActivity.inLibrary get() = host?.startup?.value != null

    private fun start(evening: (StudioActivity) -> Unit) =
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { evening(it.get()) }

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

    private fun comesIn(activity: StudioActivity) {
        activity.tap(words(P57Words.YES_PROMISE))
        activity.tap(words(P57Words.YES_COUNTS))
        val field = activity.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetText)?.action }
        assertTrue(field(AnnotatedString("Your code: ${app.mini.invitation.shown}")))
        frames.step()
        activity.tap(words(P57Words.DOOR_ENTER))
    }

    private fun saysItLostHim(activity: StudioActivity) {
        val session = assertIs<RootState.InTitle>(activity.host?.state?.value).session
        session.intent(Intent.Unlock())
        val name = inTitle.text(P57Words.LOST_NAME)
        await { activity.ring(name) != null }
        elapse(A_WHILE_MS)
        assertTrue(assertNotNull(activity.ring(name))())
        await { activity.shows(inTitle.text(P57Words.LOST_WHO)) }
        activity.tap(inTitle.text(P57Words.LOST_WHO))
        elapse(A_WHILE_MS)
        await { "\"lost\"" in pages }
    }

    private fun StudioActivity.ring(name: String): (() -> Boolean)? =
        nodes()
            .firstOrNull {
                name in
                    it.config
                        .getOrNull(SemanticsProperties.ContentDescription)
                        .orEmpty()
            }?.config
            ?.getOrNull(SemanticsActions.OnClick)
            ?.action

    private fun words(key: String) = Lexicons.defaults.text(key)

    private fun elapse(ms: Long) {
        app.tasks.scheduler.advanceTimeBy(ms)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        frames.step()
    }

    /** The key of a door is made on a real thread and takes its real time, so the story's clock alone is not enough. */
    private fun await(done: () -> Boolean) {
        repeat(MAX_FRAMES) {
            Thread.sleep(REAL_MS)
            elapse(FRAME_MS)
            if (done()) return
        }
        error("Nothing happened. The page: $pages")
    }

    private companion object {
        const val MAX_FRAMES = 2_000
        const val FIRST = 1
        const val SENTENCE = "The lake was never searched"
        const val REAL_MS = 5L
        const val FRAME_MS = 20L
        const val A_WHILE_MS = 10_000L
    }
}

internal class SealedApp : FrameApp() {
    val folder get() = File(noBackupFilesDir, "panel")
    val mini by lazy { SealedMini(this, PanelReply.write(emptyList())) }

    override fun createGraph(): AppGraph {
        val packs = mini.install(tasks.dispatchers.copy(io = Dispatchers.IO))
        return AppGraph(Invited(TestGraph(tasks, packs), PanelHost(packs, tasks.dispatchers, folder)))
    }

    private class Invited(
        ports: TestGraph,
        private val host: PanelHost,
    ) : GraphPorts by ports {
        override fun panel(packs: PackSource) = host
    }
}
