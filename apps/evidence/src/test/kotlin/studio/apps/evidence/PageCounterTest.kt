package studio.apps.evidence

import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/** The counter of the pins beside the words of a page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PageCounterTest {
    @Test
    fun overAPageTheCounterIsNarrowAndComesOutOnlyWhileItCounts() = numbers(overPage = true, false, true, false)

    @Test
    fun awayFromAPageTheCounterKeepsItsNumber() = numbers(overPage = false, true, true, true)

    /** The number in sight before a pin arrives, as it arrives, and after its moment. */
    private fun numbers(
        overPage: Boolean,
        vararg expected: Boolean,
    ) {
        val seen = mutableListOf<Boolean>()
        MountedDock(
            overPage = overPage,
            before = { seen += it.numberInSight() },
            arrival = { view ->
                view.settleShell()
                seen += view.numberInSight()
                view.advanceShell(COUNTED_MS)
                seen += view.numberInSight()
            },
        ).checkDock(visible = true)
        assertEquals(expected.toList(), seen)
    }

    /** The tab speaks as one control, so its drawn number is only in the tree of single nodes. */
    private fun ComposeView.numberInSight(): Boolean {
        fun SemanticsNode.has(): Boolean = config.contains(SemanticsProperties.Text) || children.any { it.has() }
        return (getChildAt(ROOT) as RootForTest).semanticsOwner.unmergedRootSemanticsNode.has()
    }

    private companion object {
        const val ROOT = 0
        const val COUNTED_MS = 2_600L
    }
}
