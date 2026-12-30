package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.FollowLatest
import studio.apps.chat.timeline.NewRows
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.rememberFollowLatest
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class FollowLatestTest {
    private val player = ContactId("me")
    private val other = ContactId("another")
    private val words = ChatStrings(Lexicons.defaults)
    private val state = LazyListState()
    private val covered = mutableStateOf(false)
    private var restoredUnread: NewRows? = null
    private var compositions = 0
    private val feed = mutableStateOf(rows(24))

    private fun rows(
        size: Int,
        mine: Boolean = false,
    ): Timeline<Item?> {
        val messages =
            (1..size).map { seq ->
                val speaker = if (mine && seq == size) player else other
                Item.Bubble(seq, null, speaker, Body.Text(seq.toString()))
            }
        return Timeline(messages, { checkNotNull(it).seq.toLong() }, { RowKind.BUBBLE })
    }

    private fun key() =
        state.layoutInfo.visibleItemsInfo
            .first()
            .key

    private fun conversation(check: (ComposeView) -> Unit) {
        withConversation(ChatViewport(height = 640), content = {
            StudioTheme(reduceMotion = true) {
                val rows = feed.value
                val blocked = covered.value
                val follow = rememberFollowLatest(state, rows, player, blocked, restoredUnread)
                val draw: @Composable (Item?) -> Unit =
                    remember(rows) {
                        { item ->
                            SideEffect { compositions++ }
                            Box(Modifier.fillMaxWidth().height(80.dp).semantics { testTag = "row-${item?.seq}" })
                        }
                    }
                Box(Modifier.fillMaxSize()) {
                    conversationTimeline(rows, state, follow.watch(), !blocked && follow.followBottom, draw)
                    if (!blocked) follow.chip(words, Modifier.align(Alignment.BottomCenter))
                }
            }
        }, check = check)
    }

    private fun ComposeView.heldRowTop(): Float {
        val row = chatNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == "row-19" }
        return row.positionInRoot.y
    }

    @Test
    fun heldRowResistsNoticeReplacementAndAConcurrentFooter() {
        val top = mutableIntStateOf(64)
        val bottom = mutableIntStateOf(0)
        withConversation(ChatViewport(height = 800), content = {
            StudioTheme(reduceMotion = true) {
                val rows = feed.value
                val scope = rememberCoroutineScope()
                val follow = remember { FollowLatest(state, scope, 1f, true, FollowLatest.Opening(rows, null, top)) }
                SideEffect { follow.published(rows, player, false) }
                Column(Modifier.fillMaxSize().padding(top = top.intValue.dp, bottom = bottom.intValue.dp)) {
                    conversationTimeline(rows, state, follow.watch().weight(1f), follow.followBottom) { item ->
                        Box(Modifier.fillMaxWidth().height(80.dp).semantics { testTag = "row-${item?.seq}" })
                    }
                    follow.chip(words, Modifier.height(48.dp))
                }
            }
        }) { view ->
            val start = view.heldRowTop()
            val finger = TimelineFinger(view, view.timelineNode().boundsInRoot.center)
            view.settleChat()
            top.intValue = 112
            bottom.intValue = 96
            feed.value = rows(25)
            repeat(9) {
                view.settleChat(1)
                assertEquals(start, view.heldRowTop())
            }
            assertTrue(view.chatTexts().single().contains(words.divider(1)))
            // The footer is already present. Removing the notice must not unlock the page.
            top.intValue = 0
            view.settleChat()
            assertEquals(start, view.heldRowTop())
            view.assertStableRelease(finger, start)
        }
    }

    private fun ComposeView.assertStableRelease(
        finger: TimelineFinger,
        start: Float,
    ) {
        finger.moveBy(32f)
        finger.moveBy(132f)
        settleChat()
        val moved = heldRowTop()
        assertTrue(moved > start)
        finger.moveBy(0f)
        settleChat()
        finger.lift()
        settleChat()
        assertEquals(moved, heldRowTop())
    }

    @Test
    fun openingAnOverlayKeepsTheCurrentPageAndCountsArrivalsUntilReturn() {
        conversation { view ->
            val before = compositions
            covered.value = true
            view.layoutChat()
            assertEquals(before, compositions)
            covered.value = false
            view.layoutChat()
            assertEquals(before, compositions)
            covered.value = true
            view.layoutChat()
            assertEquals(before, compositions)
            feed.value = rows(25)
            view.layoutChat()
            assertEquals(24L, key())
            assertTrue(view.chatTexts().isEmpty())
            covered.value = false
            view.layoutChat()
            assertEquals(24L, key())
            assertTrue(view.chatTexts().single().contains(words.divider(1)))
            tapChip(view)
            assertEquals(25L, key())
            assertTrue(view.chatTexts().isEmpty())
        }
    }

    @Test
    fun coveredShortHistoryNeedsNoChipWhenEverythingFits() {
        feed.value = rows(1)
        conversation { view ->
            covered.value = true
            view.layoutChat()
            feed.value = rows(3)
            view.layoutChat()
            covered.value = false
            view.layoutChat()
            assertTrue(view.chatTexts().isEmpty())
            feed.value = rows(4)
            view.layoutChat()
            assertTrue(view.chatTexts().isEmpty())
            assertEquals(4L, key())
        }
    }

    private fun tapChip(view: ComposeView) {
        val click = view.chatNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
        assertTrue(click())
        view.layoutChat()
    }

    @Test
    fun anEntireShortRowStillCountsTowardsTheFollowDistance() {
        conversation { view ->
            state.requestScrollToItem(1, 40)
            view.layoutChat()
            feed.value = rows(25)
            view.layoutChat()
            assertEquals(25L, key())
            assertTrue(view.chatTexts().isEmpty())

            state.requestScrollToItem(1, 41)
            view.layoutChat()
            val anchor = key()
            feed.value = rows(26)
            view.layoutChat()
            assertEquals(anchor, key())
            assertTrue(view.chatTexts().single().contains(words.divider(1)))
        }
    }

    @Test
    fun aReaderInHistorySeesTheChipAndCanReturnToTheFirstNewMessage() {
        conversation { view ->
            state.requestScrollToItem(9)
            view.layoutChat()
            val anchor = key()
            feed.value = rows(32)
            view.layoutChat()
            assertEquals(anchor, key())
            assertTrue(view.chatTexts().single().contains(words.divider(8)))
            tapChip(view)
            val firstNew = view.chatNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == "row-25" }
            assertEquals(view.height / 3, firstNew.boundsInRoot.top.toInt())
            assertTrue(29L in state.layoutInfo.visibleItemsInfo.map { it.key })
            // The arrow says what is still unread: he sees 25 to 29 now, so 30, 31 and 32 are left.
            assertTrue(view.chatTexts().single().contains(words.divider(3)))
            state.requestScrollToItem(10)
            view.layoutChat()
            feed.value = rows(33, mine = true)
            view.layoutChat()
            assertEquals(0, state.firstVisibleItemIndex)
            assertTrue(view.chatTexts().isEmpty())
        }
    }

    @Test
    fun anOlderSavedViewportRecoversItsUnreadChipAndItsLatestShortcut() {
        feed.value = rows(32)
        restoredUnread = NewRows(25, 8)
        state.requestScrollToItem(10)
        conversation { view ->
            assertTrue(view.chatTexts().single().contains(words.divider(8)))
            state.requestScrollToItem(0)
            view.layoutChat()
            assertTrue(view.chatTexts().isEmpty())
            state.requestScrollToItem(10)
            view.layoutChat()
            assertTrue(view.chatTexts().single().contains(words.latest))
            tapChip(view)
            assertEquals(32L, key())
            assertTrue(view.chatTexts().isEmpty())
        }
    }

    @Test
    fun unreadChipRejectsRetainedPressAfterReturningToLatest() {
        conversation { view ->
            state.requestScrollToItem(9)
            view.layoutChat()
            feed.value = rows(25)
            view.layoutChat()
            val chip = view.timelineText("↓ " + words.divider(1))
            assertTrue(chip.layoutInfo.isPlaced && chip.computeEffectiveAlpha() > 0f)
            val retained = checkNotNull(chip.config[SemanticsActions.OnClick].action)
            TimelineFinger(view, chip.touchBoundsInRoot.center).lift()
            view.layoutChat()
            assertEquals(25L, key())
            assertTrue(view.chatTexts().isEmpty())
            assertFalse(retained())
            state.requestScrollToItem(9)
            view.layoutChat()
            val anchor = key()
            assertTrue(view.chatTexts().single().contains(words.latest))
            assertFalse(retained())
            view.layoutChat()
            assertEquals(anchor, key())
            tapChip(view)
            assertEquals(25L, key())
        }
    }
}
