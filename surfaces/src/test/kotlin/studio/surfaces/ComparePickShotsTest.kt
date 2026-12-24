package studio.surfaces

import androidx.compose.runtime.Composable
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.compare.comparisonPicker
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
    val fixture = rememberPapers(filled)
    comparisonPicker(fixture.selection, ArgumentSample.CHOOSE, { null }) {}
}
