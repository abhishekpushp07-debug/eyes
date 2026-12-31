package studio.app.book3

import android.os.Looper
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.allViews
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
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
import studio.app.tap
import studio.app.titleLexicon
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.kernel.AppDispatchers
import studio.kernel.Lexicon
import studio.panel.PanelReply
import studio.script.model.Words
import studio.script.model.words.P57Words
import java.io.File
import java.time.Duration
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What an invited player does again and again, through the real activity. */
@OptIn(ExperimentalCoroutinesApi::class)
internal abstract class PanelScreens {
    @get:Rule
    val frames = ActivityFrames()
    protected val app get() = RuntimeEnvironment.getApplication() as SealedApp
    protected val pages
        get() =
            app.folder
                .walk()
                .filter { it.name == "page.jsonl" }
                .joinToString("") { it.readText() }

    /** Behind the door the panel speaks the language of the title. */
    protected val inTitle by lazy {
        val title = runBlocking { app.graph.packs.title(MINI_ID) }.getOrNull()
        titleLexicon(title?.lexicon, Words.of(title?.manifest?.locale))
    }

    protected val StudioActivity.inLibrary get() = host?.startup?.value != null

    protected fun start(evening: (StudioActivity) -> Unit) =
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { evening(it.get()) }

    /** Only for the message of a test that fails. */
    private var shown: StudioActivity? = null

    protected fun comesIn(activity: StudioActivity) {
        shown = activity
        activity.tap(atDoor(P57Words.YES_PROMISE))
        activity.tap(atDoor(P57Words.YES_COUNTS))
        val field = activity.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetText)?.action }
        assertTrue(field(AnnotatedString("Your code: ${app.mini.invitation.shown}")))
        frames.step()
        activity.tap(atDoor(P57Words.DOOR_ENTER))
    }

    protected fun saysItLostHim(activity: StudioActivity) {
        tapsTheRing(activity)
        activity.tap(inTitle.text(P57Words.LOST_WHO))
        elapse(A_WHILE_MS)
        await { "\"lost\"" in pages }
    }

    /** He reads for a while, and then one tap on the ring. */
    protected fun tapsTheRing(activity: StudioActivity) {
        seesTheRing(activity)
        elapse(A_WHILE_MS)
        touchesTheRing(activity)
        await { activity.shows(inTitle.text(P57Words.LOST_WHO)) }
    }

    protected fun touchesTheRing(activity: StudioActivity) {
        val tap =
            activity.ring
                ?.config
                ?.getOrNull(SemanticsActions.OnClick)
                ?.action
        assertTrue(assertNotNull(tap)())
    }

    protected fun seesTheRing(activity: StudioActivity) {
        await { activity.host?.state?.value is RootState.InTitle }
        assertIs<RootState.InTitle>(activity.host?.state?.value).session.intent(Intent.Unlock())
        await { activity.ring != null }
    }

    /** What the phone's own reader says of the ring besides its name, asked of the phone and not of the tree. */
    protected fun saysTheRing(activity: StudioActivity): String? {
        val ring = activity.ring ?: return null
        val root =
            activity.window.decorView.allViews
                .first { it is RootForTest }
        val info = root.accessibilityNodeProvider?.createAccessibilityNodeInfo(ring.id)
        return info?.stateDescription?.toString()
    }

    private val StudioActivity.ring
        get() =
            nodes().firstOrNull {
                inTitle.text(P57Words.LOST_NAME) in
                    it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            }

    /** At the door, and outside every title. A key without words is never what a player should see. */
    protected fun atDoor(key: String) = Words.of(SealedMini.LANGUAGE).known(key)

    protected fun words(key: String) = Words.of(null).known(key)

    private fun Lexicon.known(key: String) = text(key).also { check(key !in it) { "No words for $key" } }

    protected fun elapse(ms: Long) {
        app.tasks.scheduler.advanceTimeBy(ms)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        frames.step()
    }

    /** The key of a door is made on a real thread and takes its real time, so the story's clock alone is not enough. */
    protected fun await(done: () -> Boolean) {
        repeat(MAX_FRAMES) {
            Thread.sleep(REAL_MS)
            elapse(FRAME_MS)
            if (done()) return
        }
        val seen = shown?.nodes().orEmpty().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        error("Nothing happened. The page: $pages. The screen: ${seen.joinToString(" | ") { it.text }}")
    }

    private companion object {
        const val MAX_FRAMES = 2_000
        const val REAL_MS = 5L
        const val FRAME_MS = 20L
        const val A_WHILE_MS = 10_000L
    }
}

internal open class SealedApp : FrameApp() {
    val folder get() = File(noBackupFilesDir, "panel")
    val mini by lazy { SealedMini(this, PanelReply.write(replies())) }

    /** What the writer answers in this build. */
    protected open fun replies(): List<PanelReply> = emptyList()

    /** On what the panel works. Its disk is the `io` of it. */
    protected open fun ofPanel(): AppDispatchers = tasks.dispatchers

    override fun createGraph(): AppGraph {
        val packs = mini.install(tasks.dispatchers.copy(io = Dispatchers.IO))
        return AppGraph(Invited(TestGraph(tasks, packs), PanelHost(packs, ofPanel(), folder)))
    }

    private class Invited(
        ports: TestGraph,
        private val host: PanelHost,
    ) : GraphPorts by ports {
        override fun panel(packs: PackSource) = host
    }
}
