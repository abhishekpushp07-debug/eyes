package studio.app

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import studio.ui.hub.HubScreen
import studio.ui.hub.HubState
import studio.ui.hub.HubTitle
import studio.ui.hub.TitleScreen
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class HubFlowShotsTest {
    private val ids = listOf(MINI_ID, referenceId())
    private val packs = TestPacks(ids)

    @Test
    fun libraryAndInstalledTitlePages() {
        val entries = ids.map { HubTitle(packs.installed(it).catalog) }.toPersistentList()
        val config = ShotConfig.PhoneTall.copy(dark = true)
        Shot.capture("hub-flow-library", config) {
            StudioTheme { HubScreen(HubState.Ready(entries), {}, {}, {}) }
        }
        for ((index, title) in entries.withIndex()) {
            Shot.capture("hub-flow-page-$index", config) {
                StudioTheme { TitleScreen(title, {}, {}, {}, {}) }
            }
        }
    }

    @Test
    @LooperMode(LooperMode.Mode.PAUSED)
    @OptIn(InternalComposeUiApi::class)
    fun bootPreviewShowsDefaultAndAlternateColorSchemes() {
        val clock = BroadcastFrameClock()
        val factory =
            WindowRecomposerFactory { root ->
                root.createLifecycleAwareWindowRecomposer(Dispatchers.Main.immediate + clock)
            }
        WindowRecomposerPolicy.withFactory(factory) { captureBootPreviews() }
    }

    private fun captureBootPreviews() {
        for ((index, id) in ids.withIndex()) {
            val title = packs.installed(id)
            val profile = title.manifest.phone
            for (dark in listOf(profile.dark, !profile.dark)) {
                val config = ShotConfig.PhoneTall.copy(dark = dark)
                Shot.capture("hub-flow-boot-$index", config) {
                    StudioTheme(profile, dark) { PhonePreview(title.catalog.name, true, null) {} }
                }
            }
        }
    }
}
