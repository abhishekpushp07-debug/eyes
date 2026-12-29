package studio.app.walk

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Test
import studio.app.titleLexicon
import studio.script.model.LexKeys
import studio.script.model.Words
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // The seeded screens are measured in plain dp.
internal class StopFindingTest : WalkCase() {
    @Test fun `every stop of the practice title is a screen that a player can use`() =
        stage {
            val finding = StopFinding(it.player, it.finger, it.words)
            it.play(it.season(), atStop = listOf(finding))
            assertEquals(emptyList(), finding.found())
        }

    /** One fault on each screen, one sentence for each fault, and none for the good one. */
    @Test fun `each seeded fault is told in one sentence of its own`() =
        stage {
            val left = Words.of(null).text(LexKeys.FILES_TITLE)
            val chosen = titleLexicon(mapOf(LexKeys.FILES_TITLE to "काग़ज़"), Words.of("hi"))
            val finding = StopFinding(it.player, it.finger, chosen)
            val screens =
                listOf<Pair<String, @Composable () -> Unit>>(
                    "good" to { button("Here", ROOM) },
                    "nameless" to { button(null, ROOM) },
                    "small" to { button("Here", TINY) },
                    "covered" to {
                        BasicText("Under", style = INK)
                        BasicText("Over it", style = INK)
                    },
                    "cut" to { BasicText(LONG, Modifier.width(ROOM), INK, maxLines = 1, softWrap = false) },
                    "foreign" to { BasicText(left, Modifier, INK) },
                )
            for ((name, screen) in screens) {
                it.player.activity.setContent {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        screen()
                        BasicText("A line at the foot", Modifier.align(Alignment.BottomStart), INK)
                    }
                }
                it.player.settle()
                finding.look(name)
            }
            val found = finding.found()
            assertTrue(found.none { line -> "good" in line }, "$found")
            val said = listOf("without a name", "too small", "covers another", "cut off", "not in the language")
            val faults = screens.drop(1).map { (name, _) -> name }
            faults.zip(said).forEach { (name, words) ->
                assertTrue(found.any { line -> name in line && words in line }, "$name is missing in $found")
            }
        }

    @Composable
    private fun button(
        name: String?,
        side: Dp,
    ) = Box(
        Modifier.size(side).clickable {}.semantics { if (name != null) contentDescription = name },
    )

    private companion object {
        val ROOM = 96.dp
        val TINY = 20.dp
        val INK = TextStyle(color = Color.White)
        const val LONG = "Far more words than there is room for on this narrow strip of glass"
    }
}
