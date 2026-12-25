package studio.ui.kit

import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.kit.components.rememberStableCallback
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w600dp-h680dp-mdpi")
internal class ListsTest {
    @Test
    fun scrollingKeepsTheOverlapAndEditingRecomposesOneRow() {
        val rows = List(COUNT) { mutableStateOf("Row $it") }
        val counts = IntArray(COUNT)
        val list = LazyListState()
        withListView { advance ->
            setContent {
                list.StudioLazyColumn(
                    COUNT,
                    key = { "row-$it" },
                    contentType = { "message" },
                    modifier = Modifier.height(HEIGHT.dp),
                ) { index ->
                    val text = rows[index].value
                    Box(Modifier.height(ROW.dp)) { Text(text) }
                    SideEffect { counts[index]++ }
                }
            }
            advance()
            val first = list.visible()
            val initial = counts.copyOf()
            list.requestScrollToItem(SCROLL)
            advance()
            val second = list.visible()
            assertTrue(first.intersect(second).isNotEmpty())
            assertEquals(SCROLL, second.first())
            for (index in first) assertEquals(initial[index], counts[index])
            for (index in second - first) assertEquals(ONCE, counts[index])
            val before = counts.copyOf()
            rows[SCROLL].value = "Edited"
            advance()
            assertEquals(listOf(SCROLL), counts.indices.filter { before[it] != counts[it] })
        }
    }

    @Test
    fun reverseLayoutKeepsTheNewestLongKeyAtTheBottom() {
        val list = LazyListState()
        withListView { advance ->
            setContent {
                list.StudioLazyColumn(reverseLayout = true) {
                    items((COUNT downTo ONCE).toList(), key = Int::toLong, contentType = { "message" }) {
                        Box(Modifier.height(ROW.dp))
                    }
                    item(key = "earlier", contentType = "pill") { Box(Modifier.height(ROW.dp)) }
                }
            }
            advance()
            assertTrue(list.layoutInfo.reverseLayout)
            assertEquals(
                COUNT.toLong(),
                list.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            list.requestScrollToItem(SCROLL)
            advance()
            assertEquals(
                (COUNT - SCROLL).toLong(),
                list.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
        }
    }

    @Test
    fun callbackKeepsItsIdentityWhileTheHandlerChanges() {
        val suffix = mutableStateOf("a")
        var selected = ""
        var callback: ((String) -> Unit)? = null
        withListView { advance ->
            setContent {
                val version = suffix.value
                val action = rememberStableCallback<String> { selected = it + version }
                SideEffect { callback = action }
            }
            advance()
            val retained = checkNotNull(callback)
            suffix.value = "b"
            advance()
            assertSame(retained, callback)
            retained("row-")
            assertEquals("row-b", selected)
        }
    }

    private fun LazyListState.visible(): Set<Int> = layoutInfo.visibleItemsInfo.map { it.index }.toSet()

    /** Drive a real Compose frame after every mutation, independently of Robolectric's vsync scheduling. */
    private fun withListView(block: ComposeView.(() -> Unit) -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            val clock = BroadcastFrameClock()
            val scope = CoroutineScope(Dispatchers.Main.immediate + clock)
            val recomposer = Recomposer(scope.coroutineContext)
            val view = ComposeView(activity.get())
            view.setParentCompositionContext(recomposer)
            activity.get().setContentView(view)
            scope.launch(start = CoroutineStart.UNDISPATCHED) { recomposer.runRecomposeAndApplyChanges() }
            var time = START
            try {
                view.block {
                    time += FRAME_NS
                    view.frame(clock, time)
                }
            } finally {
                view.disposeComposition()
                recomposer.cancel()
                scope.cancel()
            }
        }
    }

    private fun ComposeView.frame(
        clock: BroadcastFrameClock,
        time: Long,
    ) {
        val main = shadowOf(Looper.getMainLooper())
        Snapshot.sendApplyNotifications()
        main.idle()
        clock.sendFrame(time)
        Snapshot.sendApplyNotifications()
        main.idle()
        val spec = View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY)
        measure(spec, spec)
        layout(ORIGIN, ORIGIN, HEIGHT, HEIGHT)
    }

    private companion object {
        const val COUNT = 1_000
        const val ROW = 20
        const val HEIGHT = 520
        const val SCROLL = 20
        const val START = 0L
        const val FRAME_NS = 16_666_667L
        const val ORIGIN = 0
        const val ONCE = 1
    }
}
