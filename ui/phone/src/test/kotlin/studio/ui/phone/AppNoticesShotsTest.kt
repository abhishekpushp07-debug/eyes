package studio.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.ui.phone.notify.AppNotice
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.appNoticeSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Identifiers represent two independent sample apps.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AppNoticesShotsTest {
    @Test
    fun externalAssetAndLetteredFallback() {
        val first = AppNotice(AppId("one"), "Journal", "From desk “New”", AssetId("logo"))
        val second = AppNotice(AppId("two"), "Weather", "2 reports")
        val icons = mutableSetOf<AppId>()
        val tapped = mutableListOf<AppNotice>()
        val style =
            NoticeStyle<AppId>(noticeStyle(true).palette, { SideEffect { icons.add(it.context) } }) { it.preview }
        withShell({
            Column {
                appNoticeSurface(1L, first, style, tapped::add)
                appNoticeSurface(2L, second, style, tapped::add)
            }
        }) { view ->
            assertEquals(setOf(first.app), icons)
            val cards = view.shellNodes().filter { it.noticeDescription() != null }
            assertEquals(listOf("From desk\n“New”", "2 reports"), cards.map { it.noticeDescription() })
            assertTrue(
                cards
                    .last()
                    .config[SemanticsActions.OnClick]
                    .action
                    ?.invoke() == true,
            )
            assertEquals(second.tap(), tapped.single())
        }
    }
}
