package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
    fun coveredShortHistoryStillShowsItsChipWhenEverythingFits() {
        feed.value = rows(1)
        conversation { view ->
            covered.value = true
            view.layoutChat()
            feed.value = rows(3)
            view.layoutChat()
            covered.value = false
            view.layoutChat()
            assertTrue(view.chatTexts().single().contains(words.divider(2)))
            tapChip(view)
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
            assertTrue(view.chatTexts().single().contains(words.divider(8)))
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
}
