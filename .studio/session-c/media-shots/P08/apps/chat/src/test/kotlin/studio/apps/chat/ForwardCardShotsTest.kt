package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ForwardCard
import studio.apps.chat.media.ForwardTarget
import studio.apps.chat.media.forwardCardView
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class ForwardCardShotsTest {
    @Test
    fun render() {
        val bundle = ForwardCard.Bundle("Sample group", 14, ForwardTarget("group", 1L))
        val items = ForwardCard.Items(listOf("First note", "Second note"))
        for (outgoing in listOf(false, true)) {
            cardShot("forward-$outgoing", outgoing = outgoing) {
                forwardCardView(bundle, true, { sequenceOf("Line one", "Line two") }, {}, Modifier.width(276.dp))
            }
        }
        cardShot("forward-items") { forwardCardView(items, true, { emptySequence() }, {}) }
    }
}
