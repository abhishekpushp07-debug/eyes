package studio.app

import android.os.Looper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SaveFlowApp::class, qualifiers = "w360dp-h720dp-mdpi")
internal class SaveRecoveryFlowTest {
    @get:Rule
    val frames = ActivityFrames()
    private val app get() = RuntimeEnvironment.getApplication() as SaveFlowApp

    @Test
    fun fullDiskWarnsOnlyAfterThirtySecondsAndClearsOnSuccess() {
        withTitle { activity, session ->
            app.fixture.diskFull = true
            session.intent(Intent.View(ViewState(route = "phone")))
            await { session.state.value.saveHealth is SaveHealth.FAILING }
            assertFalse(activity.shows(WARNING))
            elapse(BEFORE_WARNING_MS)
            assertFalse(activity.shows(WARNING))
            await { activity.shows(WARNING) }
            assertIs<SaveHealth.FAILING>(session.state.value.saveHealth)
            app.fixture.diskFull = false
            elapse(RETRY_MS)
            await { session.state.value.saveHealth == SaveHealth.OK && !activity.shows(WARNING) }
            activity.host?.exit()
            await { activity.host?.state?.value is RootState.Hub }
            assertEquals(RootState.Hub(), activity.host?.state?.value)
        }
    }

    @Test
    fun aFailureOnTheLastWriteKeepsTheStorageActionOnScreen() {
        withTitle { activity, session ->
            app.fixture.diskFull = true
            session.intent(Intent.View(ViewState(route = "phone")))
            activity.host?.exit { activity.finish() }
            await { activity.shows("Free some space") }
            assertFalse(activity.isFinishing)
            assertEquals(RootState.Hub(BootResult.Failure.Storage.message, MINI_ID), activity.host?.state?.value)
        }
    }

    private fun withTitle(check: (StudioActivity, TitleSession) -> Unit) {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val host = checkNotNull(activity.host)
            await { host.startup.value != null }
            if (soloTitle == null) host.open(MINI_ID)
            await { host.state.value is RootState.InTitle }
            check(activity, assertIs<RootState.InTitle>(host.state.value).session)
        }
    }

    private fun elapse(ms: Long) {
        app.tasks.scheduler.advanceTimeBy(ms)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        frames.step()
    }

    private fun await(done: () -> Boolean) {
        repeat(MAX_FRAMES) {
            frames.step()
            if (done()) return
        }
        error("Expected save recovery frame")
    }
}

internal class SaveFlowApp : FrameApp() {
    val fixture by lazy { TestGraph(tasks, TestPacks()) }

    override fun createGraph(): AppGraph = fixture.graph
}

private const val WARNING = "Progress isn’t saving"
private const val MAX_FRAMES = 200
private const val BEFORE_WARNING_MS = 29_000L
private const val RETRY_MS = 10_000L
