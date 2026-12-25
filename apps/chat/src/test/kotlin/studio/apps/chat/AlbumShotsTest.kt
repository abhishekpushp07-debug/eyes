package studio.apps.chat

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.AlbumKind
import studio.apps.chat.media.OpenedAlbum
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.albumGrid
import studio.apps.chat.media.albumViewer
import studio.ui.testkit.Shot
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class AlbumShotsTest {
    @Test
    fun render() {
        for (size in listOf(2, 3, 4, 6)) {
            cardShot("album-$size") {
                albumGrid(size, {}) {
                    val scale = if (size == 3 && it == 0) ContentScale.Fit else ContentScale.Crop
                    cornerImage(it % 2 == 1, scale = scale)
                }
            }
        }
        for (kind in listOf(AlbumKind.SCAN, AlbumKind.SCREENSHOT)) {
            val album = OpenedAlbum(List(2) { ZoomState(IntSize(320, 240), IntSize(412, 915)) }, 0, kind)
            Shot.capture("page-${kind.name.lowercase()}") {
                albumViewer(album, {}) { cornerImage(it == 1, Modifier.size(320.dp, 240.dp)) }
            }
        }
    }
}
