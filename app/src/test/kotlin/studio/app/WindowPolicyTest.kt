package studio.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.TitleId
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp")
internal class WindowPolicyTest {
    @get:Rule
    val frames = ActivityFrames()

    @Test
    fun mountedPhoneCanLoadOutsideTheDeferredComposition() {
        // A non-local return in the keyed phone frame previously escaped as invalid bytecode.
        Class.forName("studio.app.PlayPhoneKt")
    }

    @Test
    fun unfoldAndFoldKeepTheScreenAndTheLiveSession() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val host = requireNotNull(activity.host)
            pumpUntil { host.startup.value != null }
            val selected = soloTitle ?: TitleId("mini")
            if (soloTitle == null) host.open(selected)
            pumpUntil { host.state.value is RootState.InTitle }
            val route = assertIs<RootState.InTitle>(host.state.value)
            assertEquals(selected, route.titleId)
            val windows =
                listOf(
                    FOLD_WIDTH to FOLD_HEIGHT,
                    PHONE_HEIGHT to PHONE_WIDTH,
                    SHORT_HEIGHT to SHORT_WIDTH,
                    PHONE_WIDTH to PHONE_HEIGHT,
                )
            for ((width, height) in windows) {
                val config = Configuration(activity.resources.configuration)
                config.screenWidthDp = width
                config.screenHeightDp = height
                config.smallestScreenWidthDp = minOf(width, height)
                controller.configurationChange(config)
                val visible = controller.get()
                assertSame(activity, visible)
                val after = assertIs<RootState.InTitle>(requireNotNull(visible.host).state.value)
                assertSame(route.session, after.session)
                assertSame(route, after)
                val orientation =
                    if (width == FOLD_WIDTH) {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                assertEquals(orientation, visible.requestedOrientation)
            }
        }
    }

    private fun pumpUntil(ready: () -> Boolean) {
        val deadline = System.nanoTime() + Duration.ofSeconds(TIMEOUT).toNanos()
        while (!ready()) {
            check(System.nanoTime() < deadline) { "Session did not reach the expected route" }
            frames.step()
            Thread.yield()
        }
    }

    private companion object {
        const val PHONE_WIDTH = 412
        const val PHONE_HEIGHT = 915
        const val SHORT_WIDTH = 360
        const val SHORT_HEIGHT = 640
        const val FOLD_WIDTH = 840
        const val FOLD_HEIGHT = 900
        const val TIMEOUT = 30L
    }
}
