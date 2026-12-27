package studio.apps.chat

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.FollowLatest
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.plugin.evidenceSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EarlierAccessTest {
    @Test
    fun sameSlotReplacementRequiresAFreshReveal() {
        val fixture = MediaSessionFixture()
        fixture.playing().use { time ->
            val chat = TimelinePassage(fixture, time, fixture.pack)
            chat.open()
            chat.reveal(1)
            checkReplacement(fixture.thread, chat.items.filterIsInstance<Item.Bubble>().first())
        }
    }

    private fun checkReplacement(
        thread: ThreadId,
        photo: Item.Bubble,
    ) {
        val anchors = EvidenceAnchors()
        val access = EarlierAccess(thread, anchors) { true }
        val list = LazyListState(0, 200)
        val rows = Timeline<Item?>(listOf(null, photo, null), { it?.seq?.toLong() ?: -1L }, { RowKind.MEDIA })
        var generation by mutableIntStateOf(0)
        withConversation(ChatViewport(412, 915, 1.3f), content = {
            val scope = rememberCoroutineScope()
            val follow = remember { FollowLatest(list, scope, 1f, true, FollowLatest.Opening(rows, null, null)) }
            access.current = follow
            CompositionLocalProvider(LocalEvidenceAnchors provides anchors) {
                LazyColumn(
                    Modifier.fillMaxSize().then(follow.edges.modifier),
                    state = list,
                    reverseLayout = true,
                ) {
                    item { Spacer(Modifier.size(279.dp, 1093.dp)) }
                    item(key = photo.seq.toLong()) {
                        key(generation) { Spacer(Modifier.size(279.dp, 209.dp).evidenceSource(thread, photo.seq)) }
                    }
                    item { Spacer(Modifier.size(279.dp, 500.dp)) }
                }
            }
        }) { view ->
            fun source() = checkNotNull(anchors.source(thread, photo.seq))

            val first = source()
            val before = first.boundsInRoot()
            assertEquals(22f, before.height)
            val stale = checkNotNull(access.offer(thread))
            generation++
            view.layoutChat()
            assertNotSame(first, source())
            assertEquals(before, source().boundsInRoot())
            assertFalse(stale())
            val fresh = checkNotNull(access.offer(thread))
            assertTrue(fresh())
            assertFalse(fresh())
            view.layoutChat()
            assertEquals(209f, source().boundsInRoot().height)
        }
    }
}
