package studio.app

import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FlowApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class BootFlowTest {
    @get:Rule
    val frames = ActivityFrames()

    @Test
    fun libraryToInstalledPhoneAndBack() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            open(owner.get())
            leave(owner.get())
        }
    }

    @Test
    fun unreadableEpisodeReturnsToTheSameShelfAndRetries() {
        val app = RuntimeEnvironment.getApplication() as FlowApp
        val name =
            app.packs
                .installed(MINI_ID)
                .catalog.name
        app.damaged = true
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            awaitFrame { activity.shows(name) }
            val shelf = checkNotNull(activity.host?.library)
            activity.tap(name)
            awaitFrame { activity.shows("Play") }
            activity.tap("Play")
            app.allowEpisode.complete(Unit)
            awaitFrame { activity.shows("The story couldn’t open.") }
            assertEquals(MINI_ID, assertIs<RootState.Hub>(activity.host?.state?.value).failedTitle)
            assertTrue(shelf === activity.host?.library)
            app.damaged = false
            activity.tap("Try again")
            awaitFrame { activity.hasPhone() }
            assertEquals(MINI_ID, assertIs<RootState.InTitle>(activity.host?.state?.value).titleId)
            assertFalse(activity.shows("Try again"))
            leave(activity)
        }
    }

    @Test
    fun aRecoveredBackupShowsOneNoticeAndThenClearsIt() {
        val app = RuntimeEnvironment.getApplication() as FlowApp
        val store = app.graph.store(MINI_ID)
        val file =
            SaveFile(
                MINI_ID,
                app.packs
                    .installed(MINI_ID)
                    .manifest.version,
            )
        assertIs<Outcome.Ok<Unit>>(store.save(file))
        assertTrue(store.files.rename(AtomicStore.MAIN, AtomicStore.BACKUP))
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            awaitFrame { activity.shows("Continue") }
            activity.tap("Continue")
            app.allowEpisode.complete(Unit)
            val text = "Your progress was restored from a backup."
            awaitFrame { activity.hasPhone() && activity.shows(text) }
            val session = assertIs<RootState.InTitle>(activity.host?.state?.value).session
            awaitFrame { !activity.shows(text) && session.state.value.notice == null }
            leave(activity)
        }
    }

    @Test
    fun aFaultCanReturnToTheUnsentMessage() {
        val app = RuntimeEnvironment.getApplication() as FlowApp
        app.failAfterSend = true
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val session = open(activity)
            val notice =
                session.state.value.director.notices
                    .single()
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.setAutoSend(true)
            session.intent(Intent.Unlock(notice))
            awaitFrame { activity.shows("Support code OP_INVALID") }
            assertTrue(activity.shows("Leave this episode"))
            assertFalse(activity.hasPhone())
            activity.tap("Go back one step")
            awaitFrame { activity.hasPhone() && session.state.value.director.ready != null }
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            activity.onBackPressedDispatcher.onBackPressed()
            awaitFrame { session.state.value.director.ready == null && activity.hasPhone() }
            leave(activity)
        }
    }

    @Test
    fun savedSelectionRebuildsAnIndependentReader() {
        val saved = Bundle()
        val first = Robolectric.buildActivity(StudioActivity::class.java).setup()
        val original = open(first.get())
        first
            .pause()
            .saveInstanceState(saved)
            .stop()
            .destroy()
        awaitFrame { original.state.value.status == SessionStatus.CLOSED }
        Robolectric.buildActivity(StudioActivity::class.java).setup(saved).use { next ->
            val activity = next.get()
            awaitFrame { activity.hasPhone() }
            val restored = assertIs<RootState.InTitle>(activity.host?.state?.value)
            assertEquals(MINI_ID, restored.titleId)
            assertNotSame(original, restored.session)
            leave(activity)
        }
    }

    private fun open(activity: StudioActivity): TitleSession {
        val app = activity.application as FlowApp
        val name =
            app.packs
                .installed(MINI_ID)
                .catalog.name
        val other =
            app.packs
                .installed(referenceId())
                .catalog.name
        awaitFrame { activity.shows(name) && activity.shows(other) }
        val librarySettings =
            activity
                .nodes()
                .first { it.hasText("Settings") }
                .boundsInWindow.center
        activity.tap(name)
        awaitFrame { activity.shows("Play") }
        activity.tap("Play")
        awaitFrame { activity.host?.state?.value is RootState.Booting && activity.shows(name) }
        assertEquals(MINI_ID, activity.host?.detail?.value)
        app.allowEpisode.complete(Unit)
        awaitFrame { activity.hasPhone() }
        assertFalse(activity.shows(other))
        activity.tapAt(librarySettings)
        assertEquals(false, activity.host?.settingsVisible?.value)
        assertTrue(activity.hasPhone())
        val route = assertIs<RootState.InTitle>(activity.host?.state?.value)
        assertEquals(MINI_ID, route.titleId)
        return route.session
    }

    private fun awaitFrame(complete: () -> Boolean) {
        repeat(MAX_FRAMES) {
            frames.step()
            if (complete()) return
            Thread.yield()
        }
        error("The Studio activity did not reach the expected frame")
    }

    /** The real opening scene owns Back until its mandatory choice has been made. */
    private fun finishOpeningScene(
        activity: StudioActivity,
        session: TitleSession,
    ) {
        session.intent(Intent.SetPace(Pace.INSTANT))
        awaitFrame {
            val label =
                session.state.value.interaction
                    ?.options
                    ?.firstOrNull()
                    ?.label
            label != null && activity.shows(label)
        }
        val option = requireNotNull(session.state.value.interaction).options.first().label
        activity.onBackPressedDispatcher.onBackPressed()
        frames.step()
        assertTrue(activity.shows(option))
        activity.tap(option)
        awaitFrame { session.state.value.director.scene == null && !activity.shows(option) }
    }

    private fun leave(activity: StudioActivity) {
        val session = assertIs<RootState.InTitle>(activity.host?.state?.value).session
        if (session.state.value.director.scene != null) finishOpeningScene(activity, session)
        val name =
            (activity.application as FlowApp)
                .packs
                .installed(MINI_ID)
                .catalog.name
        activity.onBackPressedDispatcher.onBackPressed()
        awaitFrame {
            val ready = activity.nodes().any { it.hasText("Continue") && it.hasText(name) }
            if (activity.shows("Your library")) assertTrue(ready, "The first visible shelf must include Continue")
            ready
        }
        assertIs<RootState.Hub>(activity.host?.state?.value)
    }
}

/** Pause real decoding at the episode boundary so a fast machine cannot skip the boot frame under test. */
internal class FlowApp : FrameApp() {
    val packs by lazy { TestPacks(listOf(MINI_ID, referenceId())) }
    val allowEpisode = CompletableDeferred<Unit>()
    var failAfterSend = false
    var damaged = false

    override fun source(): PackSource =
        object : PackSource by packs {
            override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
                allowEpisode.await()
                if (damaged) {
                    val cast = packs.installed(key.title).cast
                    return PackReader.read(byteArrayOf(), PackExpectation(key.title, key.season, key.episode, cast))
                }
                return packs.episode(key).map { if (failAfterSend) broken(it) else it }
            }
        }

    private fun broken(pack: EpisodePack): EpisodePack {
        val cast = packs.installed(MINI_ID).cast
        val context = OpContext.InThread(cast.threads.first().id)
        val player = cast.contacts.first { it.kind == ContactKind.ME }
        val arrival = pack.ops.filterIsInstance<Op.Say>().first { it.from != player.id && it.at != null }
        val line = Op.Say(player.id, Body.Text("Send"))
        return EpisodePack(pack.header, listOf(Op.Enter(context), arrival, line, Op.Ask(FIRST)))
    }
}

private fun StudioActivity.nodes(): Sequence<SemanticsNode> =
    window.decorView
        .composeRoot()
        ?.semanticsOwner
        ?.rootSemanticsNode
        ?.walk() ?: emptySequence()

private fun StudioActivity.hasPhone(): Boolean {
    val session = (host?.state?.value as? RootState.InTitle)?.session ?: return false
    val state = session.state.value
    val minute = state.view.storyClock ?: state.view.nextTimed ?: return false
    if (!shows(minute.clock.format())) return false
    if (state.director.locked) return shows(minute.date.format())
    val place = state.director.scene?.place ?: return true
    val title = host?.title?.value ?: return false
    return shows(title.places[place.value] ?: place.value)
}

private fun StudioActivity.shows(text: String): Boolean = nodes().any { it.hasText(text) }

/** Send a physical tap where an underlying control would still be clickable through plain wallpaper. */
private fun StudioActivity.tapAt(position: Offset) {
    val start = SystemClock.uptimeMillis()
    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, position.x, position.y, FIRST)
        try {
            assertTrue(dispatchTouchEvent(event))
        } finally {
            event.recycle()
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
    }
}

private fun StudioActivity.tap(text: String) {
    val action =
        nodes()
            .filter { it.hasText(text) }
            .firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
    assertTrue(action())
}

private fun SemanticsNode.hasText(text: String): Boolean =
    config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }

private fun SemanticsNode.walk(): Sequence<SemanticsNode> =
    sequence {
        yield(this@walk)
        for (child in children) yieldAll(child.walk())
    }

private fun View.composeRoot(): ViewRootForTest? =
    when (this) {
        is ViewRootForTest -> this
        is ViewGroup -> (FIRST until childCount).firstNotNullOfOrNull { getChildAt(it).composeRoot() }
        else -> null
    }

// Bound each wait to twelve seconds on the test clock, independent of host load.
private const val MAX_FRAMES = 750
private const val FRAME_MS = 16L
private const val FIRST = 0
