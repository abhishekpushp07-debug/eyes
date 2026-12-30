package studio.ui.testkit.audit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.indexForKey
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertTrue

/** The controls that are too small, and the rows that were measured by their full size. */
internal fun ComposeView.audit(): String {
    val audit = JourneyAudit(emptySet(), resources.configuration.fontScale)
    audit.reportTarget = {}
    audit.reportTargetContext = {}
    audit.reportTargetWindow = {}
    audit.observe("Reach", this, dark = true)
    val problems = runCatching { audit.verify(emptyMap()) }.exceptionOrNull()?.message.orEmpty()
    assertTrue(problems.lines().all { it.isEmpty() || " target " in it }, problems)
    return "${problems.lines().count { " target " in it }} small, ${audit.cutRows} whole"
}

/** In the end the window is as large as the list, so its edge gives no finger more room than the eye sees. */
internal fun mounted(
    content: @Composable () -> Unit,
    check: (ComposeView) -> Unit,
) = Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
    val view = ComposeView(owner.get())
    owner.get().setContentView(view)
    view.setContent { Box { content() } }
    view.settle()
    check(view)
}

internal fun ComposeView.settle() {
    Snapshot.sendApplyNotifications()
    shadowOf(Looper.getMainLooper()).idle()
    val spec = MeasureSpec.makeMeasureSpec(LIST, MeasureSpec.EXACTLY)
    measure(spec, spec)
    layout(START, START, LIST, LIST)
}

@Composable
internal fun scrolledList(
    from: Int = START,
    enabled: Boolean = true,
    reverse: Boolean = false,
    rows: @Composable () -> Unit,
) = Column(listArea.verticalScroll(rememberScrollState(from), enabled, reverseScrolling = reverse)) { rows() }

@Composable
internal fun lazyList(
    from: Int = START,
    enabled: Boolean = true,
    reverse: Boolean = false,
    rows: LazyListScope.() -> Unit,
) = LazyColumn(
    listArea,
    rememberLazyListState(START, from),
    reverseLayout = reverse,
    userScrollEnabled = enabled,
    content = rows,
)

/** A list that cuts its one item, and says how much further it goes. */
@Composable
internal fun talkingList(more: Float) {
    val says =
        Modifier.semantics {
            verticalScrollAxisRange = ScrollAxisRange({ NO_MORE }, { more })
            indexForKey { START }
            scrollBy { _, _ -> true }
        }
    Layout({ Column { below { listRow() } } }, listArea.clipToBounds().then(says)) { items, constraints ->
        val item = items.single().measure(constraints.copy(maxHeight = Constraints.Infinity, minHeight = START))
        layout(constraints.maxWidth, constraints.maxHeight) { item.place(START, START) }
    }
}

internal fun LazyListScope.lazyRows(vararg rows: @Composable () -> Unit) = items(rows.size) { rows[it]() }

@Composable
internal fun below(
    less: Int = START,
    content: @Composable () -> Unit,
) {
    gap(LIST - SEEN - less)
    content()
}

@Composable
internal fun above(content: @Composable () -> Unit) {
    content()
    gap(LIST - SEEN)
}

@Composable
internal fun gap(height: Int) = Spacer(Modifier.height(height.dp))

@Composable
internal fun listRow(
    modifier: Modifier = Modifier,
    width: Int = ROW,
    height: Int = ROW,
) = Box(modifier.size(width.dp, height.dp).clickable(onClickLabel = "Row") {})

internal fun Modifier.placedWhile(here: () -> Boolean) =
    layout { child, constraints ->
        val measured = child.measure(constraints)
        layout(measured.width, measured.height) { if (here()) measured.place(START, START) }
    }

internal const val LIST = 140
internal const val ROW = 48
internal const val TALL = 130
internal const val SEEN = 10
internal const val HIDDEN = ROW - SEEN
internal const val LESS = 1
internal const val HALF = 0.5f
internal const val QUARTERS = 4
internal const val FULL = 1f
internal const val NO_MORE = 0f
internal const val START = 0
internal val listArea = Modifier.size(LIST.dp)
