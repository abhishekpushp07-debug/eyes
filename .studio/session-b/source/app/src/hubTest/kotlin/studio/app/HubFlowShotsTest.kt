package studio.app

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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
    @Test
    fun libraryAndInstalledTitlePages() {
        val ids = listOf(MINI_ID, referenceId())
        val packs = TestPacks(ids)
        val entries = ids.map { HubTitle(packs.installed(it).catalog) }.toPersistentList()
        val config = ShotConfig.PhoneTall.copy(dark = true)
        Shot.capture("hub-flow-library", config) {
            StudioTheme { HubScreen(HubState.Ready(entries), {}, {}, {}) }
        }
        for ((index, title) in entries.withIndex()) {
            val profile = packs.installed(title.id).manifest.phone
            Shot.capture("hub-flow-page-$index", config) {
                StudioTheme { TitleScreen(title, {}, {}, {}, {}) }
            }
            Shot.capture("hub-flow-boot-$index", config.copy(dark = profile.dark)) {
                StudioTheme(profile, profile.dark) { PhonePreview(title.entry.name, true, null) {} }
            }
        }
    }
}
