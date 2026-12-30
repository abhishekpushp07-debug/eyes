package studio.ui.testkit.audit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Decisions 105 and 111. In every scene the one control shows ten dp, so without the rule it is red. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class MountedReachTest {
    @Test
    fun aControlWithoutAPlaceIsNotCountedAndTheSameOneInPlaceIs() {
        val here = mutableStateOf(true)
        mounted({
            Column {
                listRow()
                Box(Modifier.placedWhile { here.value }) { listRow(Modifier.offset(x = (LIST - SEEN).dp)) }
            }
        }) { view ->
            assertEquals(RED, view.audit())
            here.value = false
            view.settle()
            val nodes = (view.getChildAt(START) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
            assertEquals(ROWS, nodes.count { SemanticsActions.OnClick in it.config && !it.boundsInRoot.isEmpty })
            assertEquals(NOTHING, view.audit())
            here.value = true
            view.settle()
            assertEquals(RED, view.audit())
        }
    }

    @Test
    fun aRowCutByItsListIsMeasuredWholeAtBothEnds() {
        whole { scrolledList { below { listRow() } } }
        whole {
            scrolledList(from = HIDDEN) {
                listRow()
                gap(LIST)
            }
        }
        whole { scrolledList(reverse = true) { above { listRow() } } }
        whole { scrolledList(from = HIDDEN, reverse = true) { below { listRow() } } }
    }

    @Test
    fun theListMustScrollFarEnoughThatWay() {
        red { scrolledList { below(LESS) { listRow(Modifier.offset(y = LESS.dp)) } } }
        red { scrolledList(from = HIDDEN - LESS) { below(LESS) { listRow(Modifier.offset(y = HIDDEN.dp)) } } }
        red {
            scrolledList {
                listRow(Modifier.offset(y = -HIDDEN.dp))
                gap(LIST)
            }
        }
        red { scrolledList(enabled = false) { below { listRow() } } }
    }

    @Test
    fun aLazyListKnowsOnlyWhetherItGoesOn() {
        whole { lazyList { lazyRows({ gap(LIST - SEEN) }, { listRow(height = TALL) }) } }
        whole { lazyList(from = TALL - SEEN) { lazyRows({ listRow(height = TALL) }, { gap(LIST) }) } }
        whole { lazyList(reverse = true) { lazyRows({ gap(LIST - SEEN) }, { listRow(height = TALL) }) } }
        red { lazyList(enabled = false) { lazyRows({ gap(LIST - SEEN) }, { listRow() }) } }
        // A real list that cuts an item can always go on. Only one that says otherwise shows that we listen.
        whole { talkingList(more = FULL) }
        red { talkingList(more = NO_MORE) }
    }

    @Test
    fun aRowDrawnBeyondItsLazyItemStaysRed() {
        for (more in listOf(HIDDEN, LESS)) {
            val item = Modifier.height((LIST + more).dp)
            val list: @Composable () -> Unit = {
                lazyList { item { Box(item) { listRow(Modifier.offset(y = (LIST - SEEN).dp)) } } }
            }
            if (more == HIDDEN) whole(list) else red(list)
        }
    }

    @Test
    fun onlyTheEdgeOfTheListItselfCounts() {
        red { Box(listArea.clipToBounds()) { listRow(Modifier.offset(y = (LIST - SEEN).dp)) } }
        red {
            Box(listArea.clipToBounds()) {
                val higher = Modifier.wrapContentHeight(Alignment.Top, unbounded = true).height((LIST + ROW).dp)
                Column(higher.verticalScroll(rememberScrollState())) {
                    below { listRow() }
                    gap(LIST)
                }
            }
        }
        red {
            scrolledList {
                below { Box(Modifier.clipToBounds()) { listRow(Modifier.offset(x = -SEEN.dp), width = LIST) } }
            }
        }
    }

    @Test
    fun aRowUnderABarStaysRed() {
        val bar = Modifier.size(LIST.dp, SEEN.dp).semantics { contentDescription = "Bar" }
        val rows: @Composable () -> Unit = {
            scrolledList {
                below { Box { listRow(Modifier.semantics { contentDescription = "Row" }) } }
                gap(LIST)
            }
        }
        whole { Box { rows() } }
        red {
            Box {
                rows()
                Box(bar.align(Alignment.BottomStart))
            }
        }
        whole {
            Box {
                Box(bar.align(Alignment.BottomStart))
                rows()
                Box(bar)
            }
        }
    }

    @Test
    fun aBarThatHasGoneCoversNothing() {
        val here = mutableStateOf(true)
        mounted({
            Box {
                scrolledList { below { listRow() } }
                val bar = Modifier.align(Alignment.BottomStart).placedWhile { here.value }
                Box(bar) { Box(Modifier.size(LIST.dp, SEEN.dp).semantics { contentDescription = "Bar" }) }
            }
        }) { view ->
            assertEquals(RED, view.audit())
            here.value = false
            view.settle()
            assertEquals(WHOLE, view.audit())
        }
    }

    @Test
    fun onlyABarThatIsSeenCovers() {
        for ((light, verdict) in listOf(NO_LIGHT to WHOLE, DIM to RED)) {
            mounted({
                Box {
                    scrolledList { below { listRow() } }
                    val bar = Modifier.align(Alignment.BottomStart).graphicsLayer { alpha = light }
                    Box(bar.size(LIST.dp, SEEN.dp).semantics { contentDescription = "Bar" })
                }
            }) { assertEquals(verdict, it.audit(), "$light") }
        }
    }

    @Test
    fun aRowThatTheWindowCutsStaysRed() {
        // Its list goes on under the edge of the window, as a sheet does that has not risen.
        red { Box(Modifier.offset(y = (LIST - SEEN).dp)) { scrolledList { listRow() } } }
        red {
            Box(Modifier.offset(y = (LIST - SEEN).dp)) {
                scrolledList {
                    listRow()
                    gap(LIST)
                }
            }
        }
    }

    @Test
    fun aListInAnEmbeddedViewStaysRed() {
        red {
            Box {
                AndroidView(factory = { context ->
                    ComposeView(context).apply { setContent { scrolledList { below { listRow() } } } }
                })
                listRow()
            }
        }
    }

    @Test
    fun theWholeMustBeLargeEnoughAndFitTheList() {
        red { scrolledList { below { listRow(height = ROW - LESS) } } }
        red { scrolledList { below { listRow(width = ROW - LESS) } } }
        whole { scrolledList { below { listRow(height = LIST) } } }
        red { scrolledList { below { listRow(height = LIST + LESS) } } }
    }

    @Test
    fun aScaledRowOrListStaysRed() {
        red {
            scrolledList {
                gap(LIST - SEEN - ROW / QUARTERS)
                listRow(Modifier.scale(FULL, HALF))
                gap(LIST)
            }
        }
        red {
            Box(Modifier.scale(FULL, HALF)) {
                scrolledList {
                    below { listRow() }
                    gap(LIST)
                }
            }
        }
    }

    private fun whole(content: @Composable () -> Unit) = mounted(content) { assertEquals(WHOLE, it.audit()) }

    private fun red(content: @Composable () -> Unit) = mounted(content) { assertEquals(RED, it.audit()) }

    private companion object {
        const val ROWS = 2
        const val RED = "1 small, 0 whole"
        const val WHOLE = "0 small, 1 whole"
        const val NOTHING = "0 small, 0 whole"
        const val NO_LIGHT = 0f
        const val DIM = 0.1f
    }
}
