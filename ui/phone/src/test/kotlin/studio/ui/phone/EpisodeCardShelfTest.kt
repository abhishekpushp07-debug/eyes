package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.cards.CardReveals
import studio.ui.phone.cards.CardShelf
import studio.ui.phone.cards.EarnedCardRow
import studio.ui.phone.cards.LocalCardReveals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class EpisodeCardShelfTest {
    @Test
    fun visibleQuoteAndHeadingSurviveTheTripFromChatToTheRestoredShelf() {
        EpisodeCards().use { story ->
            val owner = story.earnSecond()
            val lines = story.expected.flatMap { listOf("${story.label} · ${it.number}", "“${it.text}”") }
            withShell({ story.row(owner) }) { view ->
                assertEquals(lines.takeLast(ROW_LINES), view.shellText())
                assertEquals(listOf("ui.card", "confirm"), story.cues)
            }
            withShell({ story.row(owner) }) { view ->
                assertEquals(lines.takeLast(ROW_LINES), view.shellText())
            }
            story.restore()
            val shelf = story.shelf
            withShell({ StudioTheme(dark = false) { CardShelf(shelf) } }) { view ->
                assertEquals(lines, view.shellText())
            }
            assertEquals(listOf("ui.card", "confirm"), story.cues)
        }
    }

    @Composable
    private fun EpisodeCards.row(owner: CardReveals) {
        StudioTheme(dark = false) {
            CompositionLocalProvider(LocalCardReveals provides owner) {
                EarnedCardRow(thread, award.series, award.number, award.text, label)
            }
        }
    }

    private companion object {
        const val ROW_LINES = 2
    }
}
