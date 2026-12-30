package studio.surfaces.grounds

import android.view.View.MeasureSpec
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
import studio.surfaces.clickable
import studio.surfaces.label
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Where his eye is led when the listener does not see what a paper has to do with it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RefusalTest {
    @Test
    fun thePaperSlidesAsideAndLiesThereAtOnceWithReducedMotion() {
        for (still in listOf(true, false)) {
            table(CaseSample.THREE, still) {
                val lay = paper(SECOND).positionInRoot.x
                refuse(SECOND)
                pass(FRAME)
                pass(FRAME)
                assertEquals(still, paper(SECOND).positionInRoot.x == lay + STRIP, "reduced: $still")
                pass(A_SECOND)
                assertEquals(lay + STRIP, paper(SECOND).positionInRoot.x)
            }
        }
    }

    @Test
    fun aPaperThatHeCannotSeeComesUnderHisEyes() {
        for (still in listOf(true, false)) {
            table(Cases.MOST, still) {
                assertTrue(paper(FIRST).boundsInRoot.isEmpty, "the newest papers lie before him")
                refuse(FIRST)
                pass(A_SECOND)
                val seen = paper(FIRST)
                assertTrue(seen.boundsInRoot.height >= seen.size.height, "${seen.boundsInRoot}")
            }
        }
    }

    @Test
    fun theWritersWaysComeUnderHisEyes() {
        for (still in listOf(true, false)) {
            table(CaseSample.THREE, still) {
                offer("Wick had the second key", LAST_WAY)
                pass(FRAME)
                pass(A_SECOND)
                val way = way(LAST_WAY)
                assertTrue(way.boundsInRoot.height >= way.size.height, "reduced: $still, ${way.boundsInRoot}")
            }
        }
    }

    private fun table(
        papers: Int,
        still: Boolean,
        play: Table.() -> Unit,
    ) {
        val frames = ViewFrames()
        frames.mount { view ->
            val table = Table(view, frames, papers)
            view.layoutParams = FrameLayout.LayoutParams(ShotConfig.PhoneSmall.widthDp, LOW)
            view.setContent {
                StudioTheme(dark = true, reduceMotion = still) {
                    CaseSample.Words("en") { CaseTable(table.sight.value, CaseHands(), CaseSample.pictures) }
                }
            }
            repeat(SETTLES) { table.pass(FRAME) }
            table.play()
        }
    }

    private class Table(
        private val view: ComposeView,
        private val frames: ViewFrames,
        private val papers: Int,
    ) {
        val sight = mutableStateOf(CaseSample.table(papers))

        fun refuse(paper: Int) {
            val strange = Cases.Weak.Foreign(CaseSample.papers[paper].target)
            sight.value = CaseSample.table(papers, stage = Stage.Refused(strange))
        }

        fun offer(vararg ways: String) {
            val strange = Cases.Weak.Foreign(CaseSample.papers[FIRST].target)
            sight.value = CaseSample.table(papers, stage = Stage.Refused(strange), offers = ways.toList())
        }

        fun pass(ms: Long) {
            frames.advance(ms)
            view.measure(exactly(ShotConfig.PhoneSmall.widthDp), exactly(LOW))
            view.layout(FIRST, FIRST, view.measuredWidth, view.measuredHeight)
        }

        fun paper(index: Int): SemanticsNode = way(CaseSample.papers[index].name)

        /** Whatever he may touch there under these words. */
        fun way(words: String): SemanticsNode {
            val root = view.getChildAt(FIRST) as RootForTest
            root.measureAndLayoutForTest()
            return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).first {
                it.clickable && words in it.label
            }
        }

        private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
    }

    private companion object {
        const val FIRST = 0
        const val LAST_WAY = "I cannot say who it was"
        const val SECOND = 1
        const val SETTLES = 4
        const val FRAME = 16L
        const val A_SECOND = 1_000L

        /** Half a small phone, as in a split window. */
        const val LOW = 400
    }
}
