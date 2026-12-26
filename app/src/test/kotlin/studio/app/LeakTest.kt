package studio.app

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.app.debug.CarryPreset
import studio.app.debug.RobotPolicy
import studio.app.debug.play
import studio.app.debug.preview
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.ui.kit.StudioTheme
import java.lang.ref.WeakReference
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class JourneyApp : FrameApp() {
    override fun source(): PackSource = TestPacks(listOf(MINI_ID, referenceId()))
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = JourneyApp::class)
internal class LeakTest {
    @get:Rule
    val frames = ActivityFrames()

    @Test
    fun releaseEachJourneyBeforeOpeningTheNext() {
        assertEquals(JOURNEYS, Journey.entries.size)
        for (screen in Journey.entries) {
            val watched = exercise(screen)
            settle()
            check(ShadowDialog.getShownDialogs().none { it.isShowing })
            // Robolectric records every shown Dialog statically, including dismissed ones.
            ShadowDialog.reset()
            watched.verify(screen)
        }
    }

    /** Keep the application and its graph alive. Pop this stack frame before requesting collection. */
    private fun exercise(screen: Journey): Watched {
        val watched = Watched()
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val app = activity.application as JourneyApp
            val scope = CoroutineScope(SupervisorJob() + app.tasks.dispatchers.main)
            val host = RootHost(app.graph, scope, null)
            host.start(null)
            host.onStart()
            settle()
            scope.launch { check(host.reset(MINI_ID)) }
            settle()
            host.open(MINI_ID)
            settle()
            val session = assertIs<RootState.InTitle>(host.state.value).session
            watched.add("session", session)
            watched.add("host", host)
            prepare(host, session, screen)
            mount(activity, host, watched, screen)
            settle()
            screen.exercise(activity, session, frames)
            host.exit()
            settle()
            assertEquals(SessionStatus.CLOSED, session.state.value.status)
            if (screen == Journey.SWITCH) {
                host.open(referenceId())
                settle()
                val second = assertIs<RootState.InTitle>(host.state.value)
                assertEquals(referenceId(), second.titleId)
                watched.add("second", second.session)
            }
            host.destroy(finishing = true)
            settle()
        }
        return watched
    }

    private fun prepare(
        host: RootHost,
        session: TitleSession,
        screen: Journey,
    ) {
        val title = checkNotNull(host.title.value)
        when (screen) {
            Journey.CONVERSATION -> {
                val target = title.cast.threads.first()
                session.intent(Intent.Route("app/${target.host.value}", target.id, session.state.value.playback))
                settle()
                assertEquals(target.id, session.state.value.viewState.openThread)
            }

            Journey.NOTEBOOK -> {
                val ledger = title.manifest.apps.first { it.kind == "ledger" }
                val route = "app/${ledger.id.value}"
                session.intent(Intent.Route(route, null, session.state.value.playback))
                settle()
                assertEquals(route, session.state.value.viewState.route)
            }

            Journey.SETTINGS -> {
                host.settingsVisible.value = true
            }

            Journey.END -> {
                host.scope.launch {
                    val robot = checkNotNull(host.preview(FIRST, CarryPreset.DEFAULT, SEED))
                    robot.play(session, RobotPolicy.FIRST, SEED)
                }
                repeat(END_FRAMES) {
                    if (session.state.value.status == SessionStatus.EPISODE_ENDED) return
                    frames.step()
                }
                error("Episode did not finish")
            }

            else -> {
                return
            }
        }
    }

    private fun mount(
        activity: ComponentActivity,
        host: RootHost,
        watched: Watched,
        screen: Journey,
    ) {
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        watched.add("bitmap", bitmap)
        val image = bitmap.asImageBitmap()
        val wallpaper = mutableStateOf(LockWallpaper(image, null, image))
        activity.setContent {
            PhoneFeedback(host) {
                val current = host.state.collectAsState()
                val active = current.value as? RootState.InTitle
                val feedback = LocalTitleFeedback.current
                if (active != null && feedback != null) {
                    val label = if (active.titleId == MINI_ID) "player" else "secondPlayer"
                    SideEffect { watched.add(label, feedback.audio) }
                    StudioTheme {
                        PlayPhone(host, current, host.title.collectAsState(), wallpaper) {}
                        screen.extra(host, active.session, image, watched)
                    }
                }
            }
        }
    }

    private fun settle() = repeat(SETTLE) { frames.step() }

    private companion object {
        const val JOURNEYS = 10
        const val FIRST = 1
        const val SEED = 1L
        const val SETTLE = 8
        const val SIDE = 64
        const val END_FRAMES = 2000
    }
}

internal class Watched {
    private val targets = mutableMapOf<String, MutableList<WeakReference<Any>>>()

    fun add(
        label: String,
        target: Any,
    ) {
        val references = targets.getOrPut(label) { mutableListOf() }
        if (references.none { it.get() === target }) references.add(WeakReference(target))
    }

    fun retained(): Map<String, Int> =
        targets
            .mapValues { (_, references) -> references.count { it.get() != null } }
            .filterValues { it > NONE }

    fun verify(screen: Journey) {
        check(targets.keys.containsAll(setOf("host", "session", "bitmap", "player")))
        val specific =
            when (screen) {
                Journey.PHOTO -> setOf("zoom")
                Journey.PICKER -> setOf("picker")
                Journey.OBJECT -> setOf("pin")
                Journey.SWITCH -> setOf("second", "secondPlayer")
                else -> emptySet()
            }
        check(targets.keys.containsAll(specific))
        repeat(RETRIES) {
            System.gc()
            System.runFinalization()
            if (retained().isEmpty()) return
        }
        val live = retained()
        assertTrue(live.isEmpty(), "$screen retained $live")
    }

    private companion object {
        const val NONE = 0
        const val RETRIES = 5
    }
}
