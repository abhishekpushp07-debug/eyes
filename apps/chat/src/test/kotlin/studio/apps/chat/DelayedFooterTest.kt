package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.EdgeButtons
import studio.apps.chat.timeline.FollowLatest
import studio.apps.chat.timeline.HistoryReveal
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.TextRoute
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.visibleInRoot
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.plugin.evidenceSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val UNEXPECTED_REPLY = "Unexpected reply"

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class DelayedFooterTest {
    @Test
    fun upperCornerRetiresReplacedTextBeforeFooterMeasurement() {
        checkFooter(48) { access.photos.textRows[3] = TextRoute(access.photos, 3) { true } }
        checkFooter(48) { token.value = Any() }
        checkFooter(48) {
            route.short = false
            route.measure(true, false, 10)
        }
        checkFooter(48) { replaceHeader(46) }
        checkFooter(48) { replaceHeader(48) }
        checkFooter(48) {
            header.intValue = 47
            view.settleChat(3)
            assertNull(access.photos.token())
            header.intValue = 48
            view.settleChat(3)
            checkNotNull(access.photos.token())
        }
    }

    @Test
    fun upperCornerAppliesOnlyOneFooterAndOnlyMissingPadding() {
        checkFooter(0, 167)
        checkFooter(46, 167)
        checkFooter(48, 157)
    }

    private fun checkFooter(
        height: Int,
        expected: Int = 110,
        change: Fixture.() -> Unit = {},
    ) {
        val fixture = Fixture(height)
        withConversation(content = { fixture.mount() }) { view ->
            fixture.run {
                this.view = view
                view.settleChat(6)
                route.measure(true, false, 10)
                val source = checkNotNull(access.source(3))
                assertEquals(38, source.size.height)
                assertEquals(21f, source.visibleInRoot().height)
                assertEquals(height == 48, access.photos.token() != null)
                assertEquals(height == 48, route.option() != null)
                val edge = view.chatNodes().single { SemanticsActions.OnClick in it.config }
                val press = checkNotNull(edge.config[SemanticsActions.OnClick].action)
                assertTrue(press())
                assertFalse(press())
                val field = FollowLatest::class.java.getDeclaredField("reveal").apply { isAccessible = true }
                val reveal = field.get(follow) as HistoryReveal
                assertTrue(reveal.measuring)
                val pending = reveal.measure(Modifier)
                change()
                val stillActive = reveal.measuring
                footer.value = pending
                view.settleChat(6)
                assertFalse(reveal.measuring)
                assertEquals(0, list.firstVisibleItemIndex)
                assertEquals(expected, list.firstVisibleItemScrollOffset)
                assertEquals(expected != 110, stillActive)
                assertEquals(if (expected == 167) 10 else 0, route.reserved)
                assertEquals(route.reserved, access.photos.textRows[3]?.reserved)
                assertEquals(expected == 110, access.beforeReveal == null)
            }
        }
    }

    private class Fixture(
        height: Int,
    ) {
        private val thread = ThreadId("test")
        private val anchors = EvidenceAnchors()
        val access = EarlierAccess(thread, anchors) { true }
        val list = LazyListState(0, 110)
        val token = mutableStateOf<Any?>(null)
        private val pick = Selection.Pick(null)
        val route = TextRoute(access.photos, 3) { true }
        val header = mutableIntStateOf(height)
        private val generation = mutableIntStateOf(0)
        val footer = mutableStateOf<Modifier?>(null)
        lateinit var follow: FollowLatest
        lateinit var view: ComposeView
        private val messages = (2..4).map { Item.Bubble(it, null, ContactId("peer"), Body.Text("Note")) }
        private val rows = Timeline<Item?>(messages, { checkNotNull(it).seq.toLong() }, { RowKind.BUBBLE })
        private val edges = EdgeButtons(list, rows, 48, access, access::source)

        fun replaceHeader(height: Int) {
            header.intValue = height
            generation.intValue++
            view.settleChat(3)
            assertEquals(height == 48, access.photos.token() != null)
        }

        @Composable
        fun mount() {
            val scope = rememberCoroutineScope()
            follow = remember { FollowLatest(list, scope, 1f, true, FollowLatest.Opening(rows, null, null)) }
            access.current = follow
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(LocalEvidenceAnchors provides anchors, LocalEarlierAccess provides access) {
                    Column {
                        Box(Modifier.size(48.dp)) {
                            key(generation.intValue) {
                                val more = remember { PressBounds(mutableStateOf(null)) }
                                if (header.intValue > 0) {
                                    Spacer(access.photos.more(Modifier.size(48.dp, header.intValue.dp), more))
                                }
                            }
                        }
                        history()
                        footer.value?.let {
                            Spacer(it.size(30.dp))
                            Spacer(it.size(31.dp))
                        }
                    }
                }
            }
        }

        @Composable
        private fun history() {
            val viewport = follow.edges
            Box(Modifier.size(320.dp, 200.dp).then(viewport.modifier)) {
                LazyColumn(Modifier.size(320.dp, 200.dp), state = list, reverseLayout = true) {
                    item(key = 4L) { Spacer(Modifier.size(110.dp, 289.dp).evidenceSource(thread, 4)) }
                    item(key = 3L) {
                        val press = remember { PressBounds(token) }
                        route.bindSelection(press, { true }, { true }) { pick }
                        route.bindLabel("Note")
                        route.bindReply { error(UNEXPECTED_REPLY) }
                        Spacer(Modifier.size(110.dp, 38.dp).evidenceSource(thread, 3).then(press.modifier))
                    }
                    item(key = 2L) { Spacer(Modifier.size(110.dp, 200.dp).evidenceSource(thread, 2)) }
                }
                val frame = viewport.viewport ?: return@Box
                val buttons = edges.buttons(list.layoutInfo, frame).filter { it.top }
                viewport.controls(buttons, null) { edges.current(it, frame) }
            }
        }
    }
}
