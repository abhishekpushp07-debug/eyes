package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.DocCard
import studio.apps.chat.media.docCardView
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class DocCardShotsTest {
    @Test
    fun render() {
        for (outgoing in listOf(false, true)) {
            cardShot("doc-$outgoing", outgoing = outgoing) {
                docCardView(DocCard("notes.txt", 1, "Text", "Line one\nLine two"))
            }
        }
        cardShot("doc-long") { docCardView(DocCard("sample-".repeat(8) + "document.txt", 12, "Text")) }
    }
}
