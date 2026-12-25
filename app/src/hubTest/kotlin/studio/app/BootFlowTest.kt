package studio.app

import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.Outcome
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FlowApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class BootFlowTest {
    @get:Rule
    val frames = ActivityFrames()

    @Test
    fun libraryToLockedPhoneAndBack() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val session = open(owner.get(), reference = true)
            assertTrue(session.state.value.director.locked)
            swipeToUnlock(owner.get())
            awaitFrame { !session.state.value.director.locked }
            leave(owner.get())
        }
    }

    @Test
    fun libraryToInstalledPhoneAndBack() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            open(owner.get())
            leave(owner.get())
        }
    }

    @Test
    fun aWarmLinkClosesTheWriterAndShowsItsPageInTheSameHost() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val session = open(activity)
            val host = checkNotNull(activity.host)
            val link = android.content.Intent(activity, StudioActivity::class.java)
            owner.newIntent(link.setAction(android.content.Intent.ACTION_MAIN))
            assertTrue(assertIs<RootState.InTitle>(host.state.value).session === session)
            link.action = android.content.Intent.ACTION_VIEW
            owner.newIntent(link.setData(Uri.parse("studio://title/${referenceId().value}")))
            awaitFrame { session.state.value.status == SessionStatus.CLOSED && activity.shows("Play") }
            assertTrue(activity.host === host)
            assertEquals(referenceId(), host.detail.value)
            owner.newIntent(link.setData(Uri.parse("studio://title/absent")))
            awaitFrame { activity.shows("Title not installed") }
            assertEquals(null, host.detail.value)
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
    fun coldRestoreShowsProgressWhileThePreviousReaderCloses() {
        val closing = CompletableDeferred<Unit>()
        val app = RuntimeEnvironment.getApplication() as FlowApp
        app.graph.closingHost = closing
        val saved = Bundle().apply { putString("studio.title", MINI_ID.value) }
        Robolectric.buildActivity(StudioActivity::class.java).setup(saved).use { owner ->
            val activity = owner.get()
            val host = requireNotNull(activity.host)
            try {
                frames.step()
                assertFalse(activity.shows("Opening…"))
                awaitFrame { activity.shows("Opening…") }
                assertEquals(RootState.Booting(MINI_ID), host.state.value)
                assertNull(host.startup.value)
            } finally {
                closing.complete(Unit)
                app.allowEpisode.complete(Unit)
            }
            awaitFrame { activity.hasPhone() }
            assertEquals(MINI_ID, assertIs<RootState.InTitle>(host.state.value).titleId)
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

    private fun swipeToUnlock(activity: StudioActivity) {
        val down = SystemClock.uptimeMillis()
        for (step in FIRST..DRAG_STEPS) {
            val action =
                when (step) {
                    FIRST -> MotionEvent.ACTION_DOWN
                    DRAG_STEPS -> MotionEvent.ACTION_UP
                    else -> MotionEvent.ACTION_MOVE
                }
            val y = LOCK_START - step * DRAG_STEP
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, LOCK_X, y, FIRST)
            try {
                activity.dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
            frames.step()
        }
    }

    private fun open(
        activity: StudioActivity,
        reference: Boolean = false,
    ): TitleSession {
        val chosen = if (reference) referenceId() else MINI_ID
        val alternate = if (reference) MINI_ID else referenceId()
        val app = activity.application as FlowApp
        val name =
            app.packs
                .installed(chosen)
                .catalog.name
        val other =
            app.packs
                .installed(alternate)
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
        assertEquals(chosen, activity.host?.detail?.value)
        app.allowEpisode.complete(Unit)
        awaitFrame { activity.hasPhone() }
        assertFalse(activity.shows(other))
        activity.tapAt(librarySettings)
        assertEquals(false, activity.host?.settingsVisible?.value)
        assertTrue(activity.hasPhone())
        val route = assertIs<RootState.InTitle>(activity.host?.state?.value)
        assertEquals(chosen, route.titleId)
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
        val route = assertIs<RootState.InTitle>(activity.host?.state?.value)
        val session = route.session
        if (session.state.value.director.scene != null) finishOpeningScene(activity, session)
        val name =
            (activity.application as FlowApp)
                .packs
                .installed(route.titleId)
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

private const val MAX_FRAMES = 750
private const val FIRST = 0
private const val DRAG_STEPS = 12
private const val LOCK_X = 200f
private const val LOCK_START = 500f
private const val DRAG_STEP = 25f
