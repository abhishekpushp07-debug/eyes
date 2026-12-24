package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.cards.CardStyles
import studio.ui.phone.cards.PrintedCard
import studio.ui.phone.cards.renderCardRow
import studio.ui.phone.cards.renderCardShelf
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CardShotsTest {
    @Test
    fun singleAwardAndSeries() {
        capture("card-row", false, dark = false)
        capture("card-row", false)
        capture("card-shelf", true)
    }

    private fun capture(
        name: String,
        shelf: Boolean,
        dark: Boolean = true,
    ) {
        Shot.capture(name, ShotConfig.PhoneTall.copy(dark = dark)) {
            StudioTheme(dark = dark, reduceMotion = true) {
                val colors = Studio.colors
                val style =
                    CardStyles<String>(
                        { series, number -> "$series · $number" },
                        { "“$it”" },
                        Studio.type.label.copy(color = colors.onPaper),
                        Studio.type.narration.copy(color = colors.onPaper),
                        colors.paper,
                    )
                Box(Modifier.fillMaxSize().background(colors.surface0).padding(INSET.dp)) {
                    if (shelf) renderCardShelf(cards, style) else renderCardRow(cards.last(), style, false)
                }
            }
        }
    }

    private companion object {
        const val INSET = 16
        val cards =
            listOf(
                "Read the date.",
                "Check the clock.",
                "Listen for a pause.",
                "Keep the original.",
                "Ask who saw it.",
                "Trace the route.",
                "Turn the page.",
            ).mapIndexed { index, quote -> PrintedCard("Field notes", index.inc(), quote) }.toPersistentList()
    }
}
