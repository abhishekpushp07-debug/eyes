package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SaveFlowApp::class, qualifiers = "w360dp-h640dp-mdpi")
internal class DisplayQualityFlowTest {
    @get:Rule
    val frames = ActivityFrames()

    @Test
    fun openingSettingsInsideAStoryDisablesResetsAndBackKeepsTheLiveReader() {
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val host = checkNotNull(activity.host)
            await { host.startup.value != null }
            if (soloTitle == null) host.open(MINI_ID)
            await { host.state.value is RootState.InTitle }
            val reader = assertIs<RootState.InTitle>(host.state.value).session
            host.openPlayerSettings()
            await { activity.shows("Auto-send") }
            assertFalse(activity.shows("Reset all progress"))
            activity.tap("Auto-send")
            activity.onBackPressedDispatcher.onBackPressed()
            await { !host.settingsVisible.value && host.graph.settings.state.value.autoSend }
            assertSame(reader, assertIs<RootState.InTitle>(host.state.value).session)
            assertFalse(activity.isFinishing)
        }
    }

    private fun await(ready: () -> Boolean) {
        repeat(MAX_FRAMES) {
            frames.step()
            if (ready()) return
        }
        error("Settings did not reach the expected frame")
    }
}

private const val MAX_FRAMES = 200
