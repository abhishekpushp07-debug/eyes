package studio.apps.files.calls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.persistentSetOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CallShotsTest {
    @Test
    fun whole() =
        frames("calls-whole") {
            val paper = remember { FoldedPaper(savedCalls) }
            callRows(paper, persistentSetOf(TOWER), CallActions(keep = {}))
        }

    @Test
    fun folded() =
        frames("calls-folded") {
            val paper = remember { FoldedPaper(savedCalls) }
            LaunchedEffect(paper) { paper.fold(Cell(LAST, NUMBER_CELL)) }
            callRows(paper, persistentSetOf(FIRST), CallActions({}, {}))
        }

    /** A search has brought him to a row, and he has taken it in hand for the question. */
    @Test
    fun found() =
        frames("calls-found") {
            val paper = remember { FoldedPaper(savedCalls, TOWER.inc()).apply { hold(TOWER.inc()) } }
            callRows(paper, persistentSetOf(), CallActions({}, {}))
        }

    private fun frames(
        name: String,
        view: @Composable () -> Unit,
    ) {
        for (config in listOf(ShotConfig.PhoneTall, ShotConfig.PhoneSmall)) {
            for (dark in listOf(false, true)) {
                for (font in listOf(config.fontScale, ShotConfig.ACCESSIBLE_FONT)) {
                    Shot.capture(
                        name,
                        config.copy(dark = dark, fontScale = font),
                    ) { theme(dark, view) }
                }
            }
        }
    }

    @Composable
    private fun theme(
        dark: Boolean,
        view: @Composable () -> Unit,
    ) {
        StudioTheme(dark = dark) {
            CompositionLocalProvider(LocalStudioLexicon provides Lexicon.layered(Studio.lexicon, words), view)
        }
    }
}
