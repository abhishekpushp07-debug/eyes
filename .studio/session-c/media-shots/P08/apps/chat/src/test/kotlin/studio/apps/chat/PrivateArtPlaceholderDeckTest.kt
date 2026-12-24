package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ArtPlaceholder
import studio.apps.chat.media.artPlaceholderView
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class PrivateArtPlaceholderDeckTest {
    @Test
    fun render() {
        for (dark in listOf(false, true)) {
            val config = ShotConfig.PhoneTall.copy(dark = dark)
            for (portrait in listOf(false, true)) {
                val name = if (portrait) "portrait" else "landscape"
                cardShot("art-$name", config) {
                    val card =
                        if (portrait) {
                            ArtPlaceholder("one", 3, 4, "Sender", "13.05")
                        } else {
                            ArtPlaceholder("one", 4, 3, "Sender", "13.05")
                        }
                    artPlaceholderView(card, true) { "A development sample with fine details. ".repeat(8) }
                }
            }
        }
    }
}
