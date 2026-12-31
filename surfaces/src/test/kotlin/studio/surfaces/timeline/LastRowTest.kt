package studio.surfaces.timeline

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertTrue

/** The list and the slip that lies over its foot, on a phone of 360 by 640 dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class LastRowTest {
    @Test
    fun theLastRowComesOutFromUnderTheSlip() {
        val view = NightView(NightSamples.clock)
        Glass(still = true).show({ nightList(view, Modifier.fillMaxSize()) }) {
            view.marks.tell(view.night.dials.single())
            pass()
            val rows = view.plan.rows()
            val list = nodes().first { SemanticsActions.ScrollToIndex in it.config }.config
            check(list[SemanticsActions.ScrollToIndex].action?.invoke(rows.lastIndex) == true)
            pass()
            val last = view.night.says(rows.last())
            val row = nodes(merged = true).single { last in it.names }.boundsInRoot
            val slip = view.peek.height
            assertTrue(
                !view.peek.shown.isEmpty && row.bottom <= screen.height - slip,
                "$row lies under a slip of $slip",
            )
        }
    }
}
