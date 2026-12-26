package studio.apps.chat

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import kotlinx.coroutines.CompletableDeferred
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.timeline.ConversationVisit
import studio.apps.chat.timeline.JumpMotion
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.position
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
internal class MountedPositionTest {
    private val episode = MediaSessionFixture()
    private val thread = episode.thread
    private val list = LazyListState()
    private val visiting = mutableStateOf(true)
    private val stage = mutableStateOf(Lifecycle.State.RESUMED)
    private val gesture = mutableStateOf(false)
    private val release = CompletableDeferred<Unit>()
    private val jump = JumpMotion()

    @Test
    fun restoringUsesTheRevealedSequenceAndSavesOnlyTheSettledPixelOffset() {
        withSavedPosition { view, time, initial ->
            assertEquals(
                initial.seq.toLong(),
                list.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            assertEquals(initial.offset, list.firstVisibleItemScrollOffset)
            gesture.value = true
            view.settleChat(6)
            time.advanceUntilIdle()
            assertTrue(list.isScrollInProgress)
            assertEquals(initial, time.director.state.value.viewState.scroll[thread])
            release.complete(Unit)
            view.settleChat(6)
            time.advanceUntilIdle()
            assertEquals(initial.copy(offset = 21), time.director.state.value.viewState.scroll[thread])
        }
    }

    @Test
    fun leavingTheMountedTimelineSavesItsPositionBeforeTheDragSettles() {
        withSavedPosition { view, time, initial ->
            gesture.value = true
            view.settleChat(6)
            time.advanceUntilIdle()
            assertTrue(list.isScrollInProgress)
            assertEquals(initial, time.director.state.value.viewState.scroll[thread])
            visiting.value = false
            view.settleChat(6)
            time.advanceUntilIdle()
            assertEquals(initial.copy(offset = 21), time.director.state.value.viewState.scroll[thread])
        }
    }

    @Test
    fun cancellingASameThreadBackPreviewLeavesTheActivePositionAlone() {
        stage.value = Lifecycle.State.CREATED
        withSavedPosition(noticeIndex = 25) { view, time, initial ->
            val visible = list.layoutInfo.visibleItemsInfo
            assertTrue(visible.isNotEmpty() && visible.none { it.key == initial.seq.toLong() })
            visiting.value = false
            view.settleChat(6)
            time.advanceUntilIdle()
            assertEquals(initial, time.director.state.value.viewState.scroll[thread])
        }
    }

    @Test
    fun stoppingAnActiveThreadFlushesTheHeldRow() {
        withSavedPosition { view, time, initial ->
            gesture.value = true
            view.settleChat(6)
            assertTrue(list.isScrollInProgress)
            stage.value = Lifecycle.State.CREATED
            view.settleChat(6)
            time.advanceUntilIdle()
            assertEquals(initial.copy(offset = 21), time.director.state.value.viewState.scroll[thread])
        }
    }

    @Test
    fun aNoticeTargetTakesPrecedenceOverTheSavedReadingPlace() {
        withSavedPosition(noticeIndex = 25) { _, time, initial ->
            val notice =
                time.director.state.value.view
                    .items(episode.context)[25]
                    .seq
                    .toLong()
            val visible = list.layoutInfo.visibleItemsInfo.map { it.key }
            assertTrue(notice in visible)
            assertTrue(initial.seq.toLong() !in visible)
        }
    }

    @Test
    fun aNoticeUsesTheFirstUnreadRowIfItArrivesBeforeMount() {
        withSavedPosition(openedFromNotice = true) { _, time, initial ->
            val items =
                time.director.state.value.view
                    .items(episode.context)
            val visible = list.layoutInfo.visibleItemsInfo.map { it.key }
            assertTrue(items.first().seq.toLong() in visible)
            assertTrue(initial.seq.toLong() !in visible)
        }
    }

    @Test
    fun anUntargetedNoticeOpensTheTailEvenWithAStoredReadingPlace() {
        val pack = conversation()
        episode.playing(pack).use { time ->
            val session = time.director
            val owner = open(time)
            val items =
                session.state.value.view
                    .items(episode.context)
            session.intent(Intent.Read(thread, items.last().seq, owner))
            session.intent(Intent.Scroll(thread, ScrollAnchor(items[10].seq, 13), owner, 40))
            time.advanceUntilIdle()
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val app =
                episode.cast.threads
                    .single()
                    .host
            val route = mutableStateOf(AppRoute(app, thread))
            InstalledChat(session, episode.title, pack).host.use { host ->
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route.value, host) }
                }) { view ->
                    view.settleChat(12)
                    val history = view.visibleLabels()
                    assertTrue(history.any { "Received 10" in it } && history.none { "Received 29" in it })
                    route.value = AppRoute(app, thread, openedFromNotice = true)
                    view.settleChat(12)
                    assertTrue(view.visibleLabels().any { "Received 29" in it })
                }
            }
        }
    }

    @Test
    fun anExplicitTargetWinsOverTheTailOfAnAlreadyReadNotice() {
        withSavedPosition(noticeIndex = 17, openedFromNotice = true, allRead = true) { _, time, initial ->
            val items =
                time.director.state.value.view
                    .items(episode.context)
            val visible = list.layoutInfo.visibleItemsInfo.map { it.key }
            assertTrue(items[17].seq.toLong() in visible)
            assertTrue(items.last().seq.toLong() !in visible)
            assertTrue(initial.seq.toLong() !in visible)
        }
    }

    @Test
    fun leavingAfterANoticeClearsTheOldAnchorAtTheNewestEdge() {
        withSavedPosition(openedFromNotice = true, allRead = true) { view, time, _ ->
            assertEquals(0, list.firstVisibleItemIndex)
            assertEquals(0, list.firstVisibleItemScrollOffset)
            visiting.value = false
            view.settleChat(6)
            time.advanceUntilIdle()
            assertTrue(thread !in time.director.state.value.viewState.scroll)
        }
    }

    private fun withSavedPosition(
        noticeIndex: Int? = null,
        openedFromNotice: Boolean = false,
        allRead: Boolean = false,
        check: (ComposeView, MediaSession, ScrollAnchor) -> Unit,
    ) {
        episode.playing(conversation()).use { time ->
            val session = time.director
            val owner = open(time)
            val items =
                session.state.value.view
                    .items(episode.context)
            if (allRead) {
                session.intent(Intent.Read(thread, items.last().seq, owner))
                list.requestScrollToItem(10, 13)
            }
            val initial = ScrollAnchor(items[10].seq, 13)
            session.intent(Intent.Scroll(thread, initial, owner, 40))
            time.advanceUntilIdle()
            val rows = Timeline(items.map { it.seq.toLong() }, { it }, { RowKind.BUBBLE })
            val route = ChatRoute.Thread(thread, noticeIndex?.let { items[it].seq.toLong() }, openedFromNotice)
            val visit = ConversationVisit(route, ChatPlayback(session, owner), null, list)
            withConversation(ChatViewport(height = 240), content = {
                if (visiting.value) {
                    val owner = rememberLifecycleOwner(stage.value)
                    CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                        visit.position(rows, jump, reduced = true)
                        conversationTimeline(rows, list) { Spacer(Modifier.fillMaxWidth().height(40.dp)) }
                        dragUntilReleased()
                    }
                }
            }) { view ->
                view.settleChat(6)
                check(view, time, initial)
            }
        }
    }

    @Composable
    private fun dragUntilReleased() {
        if (gesture.value) {
            LaunchedEffect(Unit) {
                list.scroll {
                    scrollBy(8f)
                    release.await()
                }
            }
        }
    }

    private fun open(time: MediaSession): Long {
        val session = time.director
        session.intent(Intent.SetPace(Pace.INSTANT))
        time.advance(0L)
        session.intent(
            Intent.Unlock(
                session.state.value.director.notices
                    .last(),
            ),
        )
        time.advanceUntilIdle()
        val owner = session.state.value.playback
        session.intent(Intent.Route("app/chat", thread, owner))
        session.intent(Intent.Focus(episode.context))
        time.advanceUntilIdle()
        return owner
    }

    private fun conversation(): EpisodePack {
        val base = episode.pack
        val sender = (base.ops[3] as Op.Say).from
        val incoming = List(30) { Op.Say(sender, Body.Text("Received $it")) }
        val ops = listOf(base.ops.first()) + incoming + base.ops[4] + base.ops.last()
        return EpisodePack(base.header, ops).withAssets(false, emptyList()).withHashes()
    }
}
