package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pill
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.notify.burstSurface
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.LocalPhonePreview
import studio.ui.phone.shell.LocalThreadNoticeSlot
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ThreadNoticeSlot
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import studio.ui.phone.shell.threadNoticeInset
import studio.ui.phone.shell.threadNoticeSpace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// The fixture uses physical mdpi coordinates and a deterministic frame clock.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ThreadNoticeSpaceTest : BannerFixture() {
    private val app = AppId("chat")
    private val thread =
        PhoneReducer.reduce(
            PhoneUiState<AppRoute>(locked = false),
            PhoneAction.OpenApp(app, AppRoute(app, ThreadId("thread"))),
        )
    private val motion = BannerMotion(0, reduceMotion = true)
    private val style = noticeStyle(false)
    private val expanded = notice.copy(sender = "Sam", preview = "First update\nSecond update\nFull spoken detail")
    private val rows = BannerBurst(listOf("One", "Two", "Three"), mapOf(0 to "A", 1 to "B", 2 to "C")).visible(700L)
    private var burst by mutableStateOf(false)
    private lateinit var inset: State<Int>
    private var hit = false

    @Composable
    private fun alerts() {
        if (burst) {
            burstSurface(rows, style.palette, motion) {
                burst = false
                true
            }
        } else {
            bannerOverlay(current, style, motion) {
                actions.add(it)
                if (it is BannerAction.DismissOverlay) current.value = null
            }
        }
    }

    @Composable
    private fun page(list: LazyListState) {
        phonePage(thread.pageLayout(), { alerts() }, Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .reportPhoneHeader()
                        .height(48.dp)
                        .testTag("header"),
                )
                Box(Modifier.weight(1f).fillMaxWidth().threadNoticeSpace()) {
                    val gap = checkNotNull(threadNoticeInset())
                    SideEffect { inset = gap }
                    list.StudioLazyColumn(reverseLayout = true, modifier = Modifier.fillMaxSize().testTag("history")) {
                        items(52, key = { it }, contentType = { Unit }) { index ->
                            val row = Modifier.fillMaxWidth().height(64.dp).clickable { hit = true }
                            Box(row, contentAlignment = Alignment.Center) {
                                BasicText("Message $index", Modifier.testTag("text-$index"))
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(48.dp).testTag("footer"))
            }
        }
    }

    @Test
    fun replacementsLeaveTheReverseAnchorAndFooterInPlaceAndTapsFollowTheActualGap() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            for (scale in listOf(1f, 1.3f, 2f)) {
                RuntimeEnvironment.setFontScale(scale)
                val list = LazyListState(7, 9)
                current.value = null
                withShell({ page(list) }) { view -> view.checkThread(list) }
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private fun ComposeView.checkThread(list: LazyListState) {
        val header = bounds("header")
        val history = bounds("history")
        val footer = bounds("footer")
        val held = bounds("text-7")
        assertEquals(header.bottom, history.top)
        current.value = notice
        settleShell()
        val initial = checkGap(1)
        current.value = expanded
        settleShell(1)
        assertTrue(checkGap(1) > initial)
        settleShell()
        val card = shellNodes().single { it.noticeDescription() == style.description(expanded) }
        assertEquals(header, bounds("header"))
        assertEquals(held, bounds("text-7"))
        gesture(128f, card.boundsInRoot.center.y, dx = 45f)
        assertEquals(BannerAction.DismissOverlay(expanded.seq), actions.last())
        settleShell()
        assertEquals(history, bounds("history"))
        assertEquals(0, inset.value)
        burst = true
        settleShell()
        checkGap(3)
        assertEquals(footer, bounds("footer"))
        assertEquals(held, bounds("text-7"))
        assertEquals(7 to 9, list.anchor())
        gesture(206f, 680f, dy = -44f)
        settleShell(90)
        val moved = list.anchor()
        assertNotEquals(7 to 9, moved)
        gesture(206f, header.bottom + 28f)
        assertFalse(burst)
        assertEquals(moved, list.anchor())
        assertEquals(history, bounds("history"))
        hit = false
        gesture(206f, header.bottom + 8f)
        assertTrue(hit)
    }

    private fun ComposeView.checkGap(count: Int): Int {
        val history = bounds("history")
        assertEquals(bounds("header").bottom + inset.value, history.top)
        assertEquals(bounds("footer").top, history.bottom)
        val cards = shellNodes().filter { it.config.contains(SemanticsProperties.LiveRegion) }
        assertEquals(count, cards.size)
        val texts =
            shellNodes(true).filter { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("text-") == true }
        assertTrue(texts.any { !it.boundsInRoot.isEmpty })
        for (card in cards) {
            val rect = card.boundsInRoot
            assertTrue(rect.height >= 48f && rect.top >= bounds("header").bottom && rect.bottom <= history.top)
            assertTrue(texts.none { rect.overlaps(it.boundsInRoot) })
        }
        return inset.value
    }

    @Test
    fun cancellingReplacementRestoresTheRetainedHistoryBelowTheNotice() {
        var replacing by mutableStateOf(false)
        var height by mutableStateOf(128.dp)
        val taps = mutableListOf<String>()
        withShell({
            phonePage(thread.pageLayout(), {
                Box(Modifier.fillMaxWidth().height(80.dp).clickable { taps.add("notice") })
            }, Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().reportPhoneHeader().height(98.dp))
                    Box(Modifier.fillMaxWidth().height(height)) {
                        val page = Modifier.fillMaxSize()
                        Box(page.threadNoticeSpace().testTag("old").clickable { taps.add("old") })
                        if (replacing) Box(page.threadNoticeSpace().clickable { taps.add("new") })
                    }
                }
            }
        }) { view ->
            val original = view.bounds("old")
            assertEquals(48f, original.height)
            replacing = true
            view.settleShell()
            view.gesture(167f, original.top)
            replacing = false
            view.settleShell()
            val restored = view.bounds("old")
            view.gesture(167f, original.top - 1f)
            view.gesture(167f, original.top)
            height = 127.dp
            view.settleShell()
            view.gesture(167f, original.top - 1f)
            assertEquals(listOf("new", "notice", "old", "old"), taps)
            assertEquals(original, restored)
            assertEquals(127f, view.bounds("old").height)
        }
    }

    @Test
    fun previewAndRetiringOwnerCannotTakeTheSlotAndShortWindowsRecover() {
        val slot = ThreadNoticeSlot()
        slot.requested.intValue = 80
        var previous by mutableStateOf(true)
        var next by mutableStateOf(false)
        withShell({
            CompositionLocalProvider(LocalThreadNoticeSlot provides slot) {
                Box(Modifier.fillMaxSize()) {
                    if (previous) Box(Modifier.fillMaxSize().threadNoticeSpace().testTag("old"))
                    if (next) Box(Modifier.fillMaxSize().threadNoticeSpace().testTag("new"))
                    CompositionLocalProvider(LocalPhonePreview provides true) {
                        assertNull(threadNoticeInset())
                        Box(Modifier.fillMaxSize().threadNoticeSpace().testTag("preview"))
                    }
                }
            }
        }) { view ->
            assertEquals(80f, view.bounds("old").top)
            assertEquals(0f, view.bounds("preview").top)
            next = true
            view.settleShell()
            assertEquals(0f, view.bounds("old").top)
            previous = false
            view.settleShell()
            assertEquals(80f, view.bounds("new").top)
            view.resizeShell(412, 127)
            assertEquals(0, slot.inset.intValue)
            assertEquals(127f, view.bounds("new").height)
            view.resizeShell(412, 128)
            assertEquals(80, slot.inset.intValue)
            assertEquals(48f, view.bounds("new").height)
            next = false
            view.settleShell()
            assertFalse(slot.mounted)
            assertEquals(0, slot.inset.intValue)
        }
    }

    @Composable
    private fun datedHistory(list: LazyListState) {
        StudioTheme {
            val theme = arrivalTheme()
            phonePage(thread.pageLayout(), {
                bannerOverlay(current, style, theme.motion) {
                    if (it is BannerAction.DismissOverlay) current.value = null
                }
            }, Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().reportPhoneHeader().height(48.dp))
                    Box(Modifier.fillMaxSize().threadNoticeSpace()) {
                        list.StudioLazyColumn(
                            reverseLayout = true,
                            modifier = Modifier.fillMaxSize().testTag("history"),
                        ) {
                            items(150, key = { it }, contentType = { Unit }) { index ->
                                Box(Modifier.fillMaxWidth().height(48.dp).testTag("row-$index"))
                            }
                        }
                        Pill("Today", modifier = Modifier.align(Alignment.TopCenter).testTag("date"))
                    }
                }
            }
        }
    }

    @Test
    fun draggingFromTheDateThenDismissingTheNoticeLeavesHistoryAtItsNewAnchor() {
        current.value = null
        val list = LazyListState(0, 9)
        withShell({ datedHistory(list) }) { view ->
            val original = view.bounds("history")
            val date = view.bounds("date")
            current.value = notice
            view.settleShell(32)
            val card = view.shellNodes().single { SemanticsProperties.LiveRegion in it.config }.boundsInRoot
            val pill = view.bounds("date")
            assertTrue(pill.top >= card.bottom)
            assertEquals(0 to 9, list.anchor())
            view.gesture(pill.center.x, pill.center.y, dy = 40f)
            view.settleShell(100)
            val earlier = list.anchor()
            assertTrue(earlier.first > 0)
            val row = "row-${earlier.first + 1}"
            val position = view.bounds(row)
            view.gesture(206f, card.center.y, dx = 42f)
            view.settleShell(52)
            assertNull(current.value)
            assertEquals(original, view.bounds("history"))
            assertEquals(date, view.bounds("date"))
            assertEquals(earlier, list.anchor())
            assertEquals(position, view.bounds(row))
        }
    }

    private fun LazyListState.anchor() = firstVisibleItemIndex to firstVisibleItemScrollOffset

    private fun ComposeView.bounds(tag: String) =
        shellNodes(true).single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }.boundsInRoot
}
