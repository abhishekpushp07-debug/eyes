package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class PhotoBubbleShotsTest {
    @Test
    fun render() {
        cardShot("photo-landscape") { samplePhoto() }
        cardShot("photo-portrait") { samplePhoto(portrait = true) }
        cardShot("photo-sent", outgoing = true) { samplePhoto(outgoing = true) }
        cardShot("photo-forward") { samplePhoto(forwarded = true) }
        cardShot("photo-pending") { samplePhoto(loading = true) }
    }
}
