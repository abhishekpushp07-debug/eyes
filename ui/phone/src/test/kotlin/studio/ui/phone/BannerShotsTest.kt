package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.bannerOverlay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Durations and text length are fixed test inputs.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BannerShotsTest {
    @Test
    fun overlaysEnterAndExitWithoutInvalidatingTheConversation() {
        val banner = mutableStateOf<Arrival<String>?>(null)
        var underneath = 0
        val style = noticeStyle(false)
        withShell({
            Box {
                SideEffect { underneath++ }
                bannerOverlay(banner, style, BannerMotion(0, false)) {}
            }
        }) { view ->
            val before = underneath
            assertTrue(before > 0)
            val cases = listOf("Direct", "Sender: Group", "App", "Reminder", "Long text ".repeat(30))
            cases.forEachIndexed { index, preview ->
                banner.value = Arrival(index.toLong(), "thread", "Name", preview)
                view.settleShell()
                assertTrue(view.shellNodes().any { it.noticeDescription()?.contains(preview) == true })
            }
            banner.value = null
            view.settleShell()
            assertTrue(view.shellNodes().none { it.noticeDescription() != null })
            assertEquals(before, underneath)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-notnight-mdpi", sdk = [Config.NEWEST_SDK])
    fun largeTypeAlertsEitherClearOrFullyCoverLauncherLabels() {
        val original = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(1.3f)
            val row =
                Arrival<NoticeTarget>(5L, NoticeTarget.Open(NoticePlayback.chat), "Jo Carter", "Are you on your way?")
            val banner = mutableStateOf<Arrival<NoticeTarget>?>(row)
            withShell({
                StudioTheme(dark = false) {
                    Column {
                        ShellGallery.clock()
                        Box(Modifier.weight(1f)) {
                            ShellGallery.home(ShellGallery.primary)
                            val theme = arrivalTheme()
                            bannerOverlay(banner, theme.alert, theme.motion) {}
                        }
                    }
                }
            }) { view ->
                view.resizeShell(360, 640)

                fun bottom(): Float {
                    view.settleShell(52)
                    val node = view.shellNodes().single { it.noticeDescription()?.contains(row.sender) == true }
                    return node.boundsInRoot.bottom
                }
                // At this scale the first row of labels occupies y=108..123 below the 56 dp tiles.
                assertTrue(bottom() <= 108f)
                banner.value = row.copy(seq = 6L, preview = "Are you on your way? We’re all waiting for you.")
                assertTrue(bottom() >= 124f)
            }
        } finally {
            RuntimeEnvironment.setFontScale(original)
        }
    }
}
