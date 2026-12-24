package studio.ui.phone

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.EndingTiming
import studio.ui.phone.lock.EpisodeEnding
import studio.ui.phone.lock.endingSurface
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeLabels
import studio.ui.phone.notify.NotifyA11y
import studio.ui.phone.notify.bannerOverlay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The samples fix clock, identity and animation timing.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class NotifySemanticsTest {
    private val labels = NotifyA11y(NoticeLabels("opens chat", "dismiss") { "new message from $it" })

    @Test
    fun lockIsAListOfButtons() {
        withShell({ lockSurface(lockSample(600L, listOf(1, 3)), lockStyle(false)) {} }) { view ->
            val nodes = view.shellNodes()
            val collection = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.CollectionInfo) }.first()
            assertEquals(2, collection.rowCount)
            val rows = nodes.filter { it.noticeDescription() != null }
            assertEquals(2, rows.size)
            assertTrue(rows.all { it.config[SemanticsProperties.Role] == Role.Button })
            assertEquals("Contact 0, A short preview, opens chat", rows.first().noticeDescription())
        }
    }

    @Test
    fun bannerAndEndingAnnouncePolitely() {
        val row = Arrival(9L, "other", "Name", "Line")
        val banner = mutableStateOf<Arrival<String>?>(row)
        val style = noticeStyle(true, labels::banner)
        withShell({ bannerOverlay(banner, style, BannerMotion(0, true)) {} }) { view ->
            val button = view.shellNodes().single { it.noticeDescription() == "Name, Line" }
            assertEquals(Role.Button, button.config[SemanticsProperties.Role])
            assertEquals(LiveRegionMode.Polite, button.config[SemanticsProperties.LiveRegion])
        }
        val ending = EpisodeEnding(row, EndingTiming(0L, 120L, 120L), EndingStage.CONTINUE)
        withShell({ endingSurface(ending, lockStyle(true), "Continue", {}) {} }) { view ->
            val regions = view.shellNodes().filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
            assertEquals(2, regions.size)
            assertEquals(Role.Button, regions.last().config[SemanticsProperties.Role])
            assertTrue(regions.all { it.config[SemanticsProperties.LiveRegion] == LiveRegionMode.Polite })
        }
    }
}
