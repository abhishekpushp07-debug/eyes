package studio.apps.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.DocCard
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.albumGrid
import studio.apps.chat.media.docCardView
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class MediaShotsTest {
    @Test
    fun render() {
        for (dark in listOf(false, true)) {
            val tall = ShotConfig.PhoneTall.copy(dark = dark)
            for (missing in listOf(false, true)) {
                cardShot("media-passage-$missing", tall) {
                    Column(verticalArrangement = Arrangement.spacedBy(MediaTokens.gap)) {
                        samplePhoto(placeholder = missing)
                        samplePhoto(outgoing = true, placeholder = missing)
                        sampleVoice(false, true, missing)
                        docCardView(DocCard("notes.txt", 1, "Text", "Line one\nLine two"))
                    }
                }
            }
        }
        val small = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT)
        cardShot("media-voice", small) { sampleVoice(false, true, false) }
        cardShot("media-album", small) { albumGrid(6, {}) { cornerImage(it % 2 == 0) } }
    }
}
