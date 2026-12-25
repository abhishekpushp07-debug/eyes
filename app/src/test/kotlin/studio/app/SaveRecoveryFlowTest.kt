package studio.app

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalTextLayoutAudit
import java.time.Duration
import kotlin.test.assertContentEquals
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
    fun warningShortensOnlyWhenTheFullMessageWouldTruncate() {
        val compact = mutableStateOf(false)
        val clock = app.fixture.graph.clock
        val failed = mutableStateOf<SaveHealth>(SaveHealth.FAILING(clock.epochMs() - BEFORE_WARNING_MS - RETRY_MS))
        var layout: TextLayoutResult? = null
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            owner.get().setContent {
                val density = LocalDensity.current
                val fontScale = if (compact.value) LARGE_SCALE else NORMAL_SCALE
                val width = if (compact.value) NARROW_WIDTH else NORMAL_WIDTH
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale),
                    LocalTextLayoutAudit provides { layout = it },
                ) {
                    StudioTheme(textScale = fontScale) {
                        Box(Modifier.width(width.dp)) { SaveWarning(failed, clock) }
                    }
                }
            }
            await { layout?.layoutInput?.text?.text == WARNING }
            assertFalse(checkNotNull(layout).hasVisualOverflow)
            compact.value = true
            await { layout.layoutInput.text.text == COMPACT_WARNING }
            assertFalse(layout.hasVisualOverflow)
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

    @Test
    fun unreadableSavesNeedConfirmationAndCancelKeepsBothFiles() {
        val slot = app.fixture.files(MINI_ID)
        val bad = "Unreadable".encodeToByteArray()
        slot.writeTemp(AtomicStore.MAIN, bad)
        slot.writeTemp(AtomicStore.BACKUP, bad)
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val host = checkNotNull(activity.host)
            await { host.startup.value != null }
            if (soloTitle == null) host.open(MINI_ID)
            await { activity.shows("Your saved progress couldn’t be read.") }
            activity.tap("Try again")
            await { activity.shows("Start over") && host.state.value is RootState.Hub }
            activity.tap("Start over")
            await { activity.shows("Reset all progress?") }
            activity.tap("Cancel")
            await { activity.shows("Start over") }
            assertContentEquals(bad, slot.read(AtomicStore.MAIN))
            assertContentEquals(bad, slot.read(AtomicStore.BACKUP))
            activity.tap("Start over")
            await { activity.shows("Reset all progress?") }
            activity.tap("Reset")
            await { host.state.value is RootState.InTitle && !activity.shows("Start over") }
            assertFalse(bad.contentEquals(slot.read(AtomicStore.MAIN)))
            assertFalse(bad.contentEquals(slot.read(AtomicStore.BACKUP)))
        }
    }

    @Test
    fun anotherTitlesSaveIsNotMisreportedAsABrokenPack() {
        val slot = app.fixture.files(MINI_ID)
        val foreign = SaveCodec.encode(SaveFile(referenceId(), VERSION))
        slot.writeTemp(AtomicStore.MAIN, foreign)
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val host = checkNotNull(activity.host)
            await { host.startup.value != null }
            if (soloTitle == null) host.open(MINI_ID)
            await { activity.shows("Start over") }
            assertEquals(BootResult.Failure.SaveDamaged.message, assertIs<RootState.Hub>(host.state.value).message)
            assertContentEquals(foreign, slot.read(AtomicStore.MAIN))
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

private const val VERSION = 1
private const val WARNING = "Progress isn’t saving"
private const val COMPACT_WARNING = "Can’t save"
private const val NORMAL_SCALE = 1f
private const val LARGE_SCALE = 1.5f
private const val NORMAL_WIDTH = 360
private const val NARROW_WIDTH = 240
private const val MAX_FRAMES = 200
private const val BEFORE_WARNING_MS = 29_000L
private const val RETRY_MS = 10_000L
