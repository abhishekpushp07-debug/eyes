package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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
    val detail =
        pairedDetails(
            mapOf("Paper" to "A4", "Face" to "Serif", "Margin" to "12 mm"),
            mapOf("Paper" to "A4", "Face" to "Mono", "Margin" to "22 mm"),
        )
    docPair(detail, "Details", "Swap", expanded = true) { samplePaper(it) }
}

@Composable
internal fun samplePaper(right: Boolean) {
    val colors = Studio.colors
    val font = if (right) FontFamily.Monospace else FontFamily.Serif
    val inset = if (right) WIDE else NARROW
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(A4)
            .background(colors.paper)
            .padding(inset.dp),
    ) {
        BasicText("WEST LIBRARY", style = Studio.type.header.copy(color = colors.onPaper, fontFamily = font))
        val body = Studio.type.bodySmall.copy(color = colors.onPaper, fontFamily = font)
        BasicText(if (right) "Service log" else "Return slip", style = body)
        BasicText("28 February 2028", style = body)
        BasicText(if (right) "01  Gate 104" else "i.  Card 104", style = body)
        BasicText(if (right) "02  Desk B" else "ii. Cart B", style = body)
    }
}

private const val A4 = 210f / 297f
private const val WIDE = 32
private const val NARROW = 20
