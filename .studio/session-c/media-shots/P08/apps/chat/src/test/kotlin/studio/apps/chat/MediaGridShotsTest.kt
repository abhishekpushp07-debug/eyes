package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.GridItem
import studio.apps.chat.media.GridKind
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.MediaTab
import studio.apps.chat.media.mediaGridView
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class MediaGridShotsTest {
    @Test
    fun render() {
        val items =
            (1L..9L).map { seq ->
                val kind = if (seq <= 7L) GridKind.PHOTO else GridKind.DOCUMENT
                GridItem(gridKey("A", seq.toInt()), "asset-$seq", kind, "Document $seq")
            }
        val grid = MediaGrid("A", items.asSequence()) { true }
        for (tab in MediaTab.entries) {
            cardShot("grid-${tab.name.lowercase()}") {
                mediaGridView(grid, {}, tab) { cornerImage(it.sequence % 2 == 0L) }
            }
        }
    }
}
