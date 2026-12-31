package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.script.model.Lexicons

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DocumentPairUiTest {
    @Test
    fun theAdapterRequiresTheRevealedFileExactPassagesAndCurrentEpisode() {
        PaperFixture(false).use { it.assertPublication() }
    }

    @Test
    fun stackedPagesClipSeparatelyAndMoveTogether() {
        spokenScreen({ Box(Modifier.size(WIDTH.dp, HEIGHT.dp)) { samplePair() } }) {
            val shown = nodes()
            val pages = pages()
            check(pages.size == TWO)
            val first = pages.first().boundsInRoot
            val second = pages.last().boundsInRoot
            check(first.width == second.width && first.bottom < second.top)
            val names = shown.filter { ArgumentSample.LIBRARY in it.label }
            check(names.size == TWO)
            check(first.contains(names.first().boundsInRoot.center))
            check(second.contains(names.last().boundsInRoot.center))
            val move =
                checkNotNull(
                    pages
                        .first()
                        .config
                        .getOrNull(SemanticsActions.ScrollBy)
                        ?.action,
                )
            check(move(NO_PAN, SHIFT))
            advance(SETTLE)
            val shifted = pages().mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }
            check(shifted.size == TWO && shifted.first().value() > NO_PAN)
            check(shifted.first().value() == shifted.last().value())
            check(nodes().filter { ArgumentSample.LIBRARY in it.label }.all { it.boundsInRoot.isEmpty })
            pick(Lexicons.defaults.text(LexKeys.COMPARE_SWAP))
            val swapped = pages().mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }
            check(swapped.size == TWO && swapped.all { it.value() == shifted.first().value() })
        }
    }

    /** What scrolls above the two words. The details below them scroll alone. */
    private fun SpokenScreen.pages(): List<SemanticsNode> {
        val words = nodes().single { it.label == Lexicons.defaults.text(LexKeys.COMPARE_SWAP) }.boundsInRoot
        return nodes().filter {
            it.config.contains(SemanticsProperties.VerticalScrollAxisRange) && it.boundsInRoot.bottom <= words.top
        }
    }

    private companion object {
        const val WIDTH = 360
        const val HEIGHT = 480
        const val NO_PAN = 0f
        const val SHIFT = 110f
        const val SETTLE = 800L
    }
}
