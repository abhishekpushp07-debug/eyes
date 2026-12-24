package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.surfaces.compare.docPair
import studio.surfaces.compare.pairedDetails
import studio.ui.kit.Studio
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DocPairShotsTest {
    @Test
    fun alignedDetailsAndNarrowSwap() {
        toolShot("papers-wide", ShotConfig.FoldOpen) { samplePair() }
        toolShot("papers-stacked", ShotConfig.PhoneSmall) { samplePair() }
    }
}

@Composable
internal fun samplePair() {
    val fixture = rememberPapers(true)
    val words = Studio.lexicon
    val pages = remember(fixture, words) { fixture.files.map { checkNotNull(fixture.render(it, words)) } }
    val detail = pairedDetails(pages.first().details, pages.last().details)
    val count = pages.maxOf { it.pages }
    docPair(detail, words.text(LexKeys.COMPARE_DETAILS), words.text(LexKeys.COMPARE_SWAP), expanded = true) { right ->
        val page = if (right) pages.last() else pages.first()
        page.draw(count)
    }
}
