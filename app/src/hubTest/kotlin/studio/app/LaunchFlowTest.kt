package studio.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.Log
import studio.platform.CrashGuard
import studio.testkit.FakeWallClock
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FlowApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class LaunchFlowTest {
    @get:Rule
    val frames = ActivityFrames()

    @Test
    fun coldLinksShowTheKnownTitleOrTheLibraryWithAnExplanation() {
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("studio://title/${MINI_ID.value}"))
                .setClass(RuntimeEnvironment.getApplication(), StudioActivity::class.java)
        Robolectric.buildActivity(StudioActivity::class.java, intent).setup().use { owner ->
            val activity = owner.get()
            awaitFrame { activity.shows("Play") }
            assertEquals(MINI_ID, activity.host?.detail?.value)
        }
        intent.data = Uri.parse("studio://title/absent")
        Robolectric.buildActivity(StudioActivity::class.java, intent).setup().use { owner ->
            val activity = owner.get()
            awaitFrame { activity.shows("Title not installed") }
            assertEquals(null, activity.host?.detail?.value)
        }
    }

    @Test
    @Config(application = CrashFlowApp::class)
    fun aCrashTakesPriorityOverAutomaticRestoreAndOffersBothActions() {
        val app = RuntimeEnvironment.getApplication()
        CrashGuard({ app.filesDir }, FakeWallClock(), BuildConfig.VERSION_NAME).use { guard ->
            guard.enter(MINI_ID)
            guard.uncaughtException(Thread.currentThread(), IllegalStateException())
        }
        val saved = Bundle().apply { putString("studio.title", MINI_ID.value) }
        val handler = Thread.getDefaultUncaughtExceptionHandler()
        val sink = Log.sink
        try {
            Robolectric.buildActivity(StudioActivity::class.java).setup(saved).use { owner ->
                val activity = owner.get()
                awaitFrame { activity.shows("The app closed unexpectedly") }
                assertIs<RootState.Hub>(activity.host?.state?.value)
                assertTrue(activity.shows("Continue"))
                assertTrue(activity.shows("Details"))
                activity.tap("Details")
                awaitFrame { activity.shows("Stay in library") }
                assertTrue(activity.shows("Continue"))
                activity.tap("Stay in library")
                awaitFrame {
                    !activity.shows("Stay in library") && !activity.shows("The app closed unexpectedly") &&
                        checkNotNull(activity.host)
                            .graph.recovery.prompt.value == null
                }
                assertIs<RootState.Hub>(activity.host?.state?.value)
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(handler)
            Log.sink = sink
        }
    }

    /** Who forgets a word shows its key, `panel.page.head`. Outside a title the words of every phase are there (decision 123). */
    @Test
    fun noPageOutsideATitleShowsTheKeyOfAWord() {
        val link = Uri.parse("studio://title/${MINI_ID.value}")
        val app = RuntimeEnvironment.getApplication()
        val intent = Intent(Intent.ACTION_VIEW, link).setClass(app, StudioActivity::class.java)
        Robolectric.buildActivity(StudioActivity::class.java, intent).setup().use { owner ->
            awaitFrame { owner.get().shows("Play") }
            owner.get().hasOnlyWords("title")
        }
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            awaitFrame { activity.shows("Your library") }
            activity.hasOnlyWords("library")
            activity.tap("Settings")
            awaitFrame { !activity.shows("Your library") }
            activity.hasOnlyWords("settings")
        }
    }

    private fun StudioActivity.hasOnlyWords(page: String) {
        repeat(ARRIVED) { frames.step() }
        val said = window.decorView.sliceNodes().flatMap { it.labels() }
        assertTrue(said.size > FEW, "$page is empty: $said")
        assertEquals(emptyList(), said.filter(KEY::matches), page)
    }

    private fun awaitFrame(visible: () -> Boolean) {
        repeat(FRAMES) {
            frames.step()
            if (visible()) return
        }
        error("The launch did not reach the expected screen")
    }

    private companion object {
        const val FRAMES = 240
        const val ARRIVED = 30
        const val FEW = 3
        val KEY = Regex("""[a-z]+(\.[a-z_]+)+""")
    }
}
