package studio.apps.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.STAMP_ALPHA
import kotlin.test.Test
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class PhotoBubbleShotsTest {
    @Test
    fun whiteTimestampAndReadReceiptRemainLegibleEvenOnWhiteArtwork() {
        val backdrop = Color.Black.copy(alpha = STAMP_ALPHA).compositeOver(Color.White)
        for (ink in listOf(Color.White, Color.Cyan)) {
            val ratio = (ink.luminance() + 0.05f) / (backdrop.luminance() + 0.05f)
            assertTrue(ratio >= 4.5f)
        }
    }

    @Test
    fun render() {
        cardShot("photo-landscape") { samplePhoto() }
        cardShot("photo-portrait") { samplePhoto(portrait = true) }
        cardShot("photo-sent", outgoing = true) { samplePhoto(outgoing = true) }
        cardShot("photo-forward") { samplePhoto(forwarded = true) }
        cardShot("photo-pending") { samplePhoto(loading = true) }
    }
}
