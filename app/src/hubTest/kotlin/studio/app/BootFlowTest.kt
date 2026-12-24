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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.script.model.ir.EpisodePack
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
    fun libraryToLockedPhoneAndBack() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val session = open(owner.get())
            swipeToUnlock(owner.get())
            awaitFrame { !session.state.value.director.locked }
            leave(owner.get())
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
            awaitFrame { activity.showsLockedPhone() }
            val restored = assertIs<RootState.InTitle>(activity.host?.state?.value)
            assertEquals(referenceId(), restored.titleId)
            assertNotSame(original, restored.session)
            leave(activity)
        }
    }

    // The miniature opens in a non-interruptible scene. The reference title starts on the real lock.
    private fun StudioActivity.showsLockedPhone(): Boolean {
        val state = (host?.state?.value as? RootState.InTitle)?.session?.state?.value ?: return false
        val minute = state.storyClock ?: state.view.nextTimed ?: return false
        return state.director.locked && shows(minute.clock.format()) && shows(minute.date.format())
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

    private fun open(activity: StudioActivity): TitleSession {
        val app = activity.application as FlowApp
        val name =
            app.packs
                .installed(referenceId())
                .catalog.name
        val other =
            app.packs
                .installed(MINI_ID)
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
        app.allowEpisode.complete(Unit)
        awaitFrame { activity.showsLockedPhone() }
        assertFalse(activity.shows(other))
        activity.tapAt(librarySettings)
        assertEquals(false, activity.host?.settingsVisible?.value)
        assertTrue(activity.showsLockedPhone())
        val route = assertIs<RootState.InTitle>(activity.host?.state?.value)
        assertEquals(referenceId(), route.titleId)
        return route.session
    }

    private fun awaitFrame(complete: () -> Boolean) {
        val started = System.nanoTime()
        do {
            frames.step()
            if (complete()) return
            Thread.yield()
        } while (System.nanoTime() - started < WAIT_NANOS)
        error("The Studio activity did not reach the expected frame")
    }

    private fun leave(activity: StudioActivity) {
        val name =
            (activity.application as FlowApp)
                .packs
                .installed(referenceId())
                .catalog.name
        activity.onBackPressedDispatcher.onBackPressed()
        awaitFrame { activity.nodes().any { it.hasText("Continue") && it.hasText(name) } }
        assertIs<RootState.Hub>(activity.host?.state?.value)
    }
}

/** Pause real decoding at the episode boundary so a fast machine cannot skip the boot frame under test. */
internal class FlowApp : FrameApp() {
    val packs by lazy { TestPacks(listOf(MINI_ID, referenceId())) }
    val allowEpisode = CompletableDeferred<Unit>()

    override fun source(): PackSource =
        object : PackSource by packs {
            override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
                allowEpisode.await()
                return packs.episode(key)
            }
        }
}

private fun StudioActivity.nodes(): Sequence<SemanticsNode> =
    window.decorView
        .composeRoot()
        ?.semanticsOwner
        ?.rootSemanticsNode
        ?.walk() ?: emptySequence()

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

private const val WAIT_NANOS = 12_000_000_000L
private const val FRAME_MS = 16L
private const val FIRST = 0
private const val DRAG_STEPS = 12
private const val LOCK_X = 200f
private const val LOCK_START = 500f
private const val DRAG_STEP = 25f
