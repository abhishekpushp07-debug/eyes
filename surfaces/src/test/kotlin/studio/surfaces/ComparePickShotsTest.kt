package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.compare.ComparePick
import studio.surfaces.compare.PickLabel
import studio.surfaces.compare.comparePick
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ComparePickShotsTest {
    @Test
    fun emptySlotThenTwoDocuments() {
        for (filled in listOf(false, true)) {
            toolShot("compare-pick-$filled", ShotConfig.PhoneTall) {
                pickSample(filled)
            }
        }
    }
}

@Composable
internal fun pickSample(filled: Boolean) {
    val picker =
        remember {
            ComparePick(listOf(ArgumentSample.SERVICE, ArgumentSample.GATE), setOf("document")) { "document" }
                .apply { if (filled) pick(candidates.first()) }
        }
    val label: (String) -> PickLabel = { title ->
        PickLabel(if (title == ArgumentSample.SERVICE) "service" else "gate", title)
    }
    comparePick(picker, ArgumentSample.CHOOSE, label, {}) {
        if (it == null) samplePaper(false) else samplePair()
    }
}
