package studio.apps.files.calls

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.rowSource
import studio.apps.files.playing
import studio.kernel.Lexicon
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A row that he touched on his line, opened in its paper from outside the app of files. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class RowSourceTest {
    @Test
    fun thePaperLiesOpenAtTheRowAndTheRowIsMarked() =
        callTitle.playing(callPack).use { run ->
            val row = rowSource(run.director, callTitle.cast, callPack)
            callScreen({
                StudioTheme(dark = true) {
                    val lexicon = Lexicon.layered(Studio.lexicon, words)
                    CompositionLocalProvider(LocalStudioLexicon provides lexicon) { row(sixtyCalls.target(DEEP)) }
                }
            }) {
                repeat(ROUNDS) {
                    pass(ROUND)
                    run.advanceUntilIdle()
                }
                val rows =
                    nodes().mapNotNull { node ->
                        val heard = node.config.getOrNull(SemanticsProperties.ContentDescription)?.first()
                        heard?.let(ROW::find)?.let { it.groupValues.last().toInt() to node }
                    }
                assertEquals(DEEP, rows.first().first)
                val marked = rows.filter { it.second.config.getOrNull(SemanticsProperties.Selected) == true }
                assertEquals(listOf(DEEP), marked.map { it.first })
                // Outside the app of files nothing can be kept, so nothing offers it.
                assertNull(
                    rows
                        .first()
                        .second.config
                        .getOrNull(SemanticsProperties.StateDescription),
                )
            }
        }

    private companion object {
        const val DEEP = 41
        const val ROUNDS = 4
        const val ROUND = 200L
        val ROW = Regex("^Row (\\d+), ")
    }
}
