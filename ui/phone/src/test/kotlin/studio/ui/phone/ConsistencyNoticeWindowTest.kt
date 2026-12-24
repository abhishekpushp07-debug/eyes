package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.StoryInstant
import studio.script.model.AttentionMode
import studio.script.model.PacingProfile
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticePlayback.Companion.sms
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.notify.NoticeFrame
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.shadePanel
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic timeline, sample intervals, visible dimensions and step counts.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ConsistencyNoticeWindowTest {
    private val threads = listOf(chat, group, sms)
    private val events = List(50) { threads[it % threads.size] }
    private val ops =
        events.flatMapIndexed { i, context ->
            listOf(Op.Enter(context), Op.Say(sender, Body.Text("Line $i"), StoryInstant(360L + i)))
        }
    private val program = NoticeProgram(ops, false)
    private val pacing = PacingProfile(minTypingMs = 1_300L, maxTypingMs = 1_400L, floorMs = 400L, ceilMs = 900L)
    private val manifest =
        program.title.manifest.run {
            TitleManifest(
                id,
                name,
                version,
                engineApi,
                seasons = seasons,
                pacing = this@ConsistencyNoticeWindowTest.pacing,
                attention = AttentionMode.FREE,
            )
        }
    private val title = program.title.copy(manifest = manifest)
    private val sample = lockStyle(false)
    private val card = NoticeStyle<NoticeTarget>(sample.card.palette, {}, { "lock-${it.seq}" })
    private val style = LockStyle(card, sample.clock, sample.date, sample.insertionMs, sample.wallpaper)
    private var multi = 0
    private var grouped = 0
    private var banners = 0
    private var reads = 0

    private fun session() =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, program.episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    @Test
    fun fiftyDirectorDeliveriesKeepBothMountedListsOrderedAndBadgesConsistent() =
        session().use { time ->
            val owner = time.director
            val notices = SessionNotices(owner, title, time.clock, time.scope)
            time.advance(0L)
            owner.intent(Intent.Unlock())
            time.advance(0L)
            withShell({ surfaces(notices) }) { view ->
                events.indices.forEach { index ->
                    val limit = time.nowMs + 6_000L
                    while (owner.state.value.view.revealed <= index && time.nowMs < limit) time.advance(25L)
                    assertEquals(index + 1, owner.state.value.view.revealed)
                    if (index % 4 == 3) {
                        val read = events[index]
                        owner.intent(Intent.Focus(read))
                        time.advance(0L)
                        owner.intent(Intent.View(read.id, index + 1, owner.state.value.playback))
                        time.advance(0L)
                        assertEquals(index + 1, owner.state.value.readThrough[read.id])
                        reads++
                    }
                    view.settleShell()
                    compare(view, notices.state.value, owner.state.value)
                }
            }
            assertTrue(multi > 0 && grouped > 0 && banners > 0)
            assertEquals(12, reads)
        }

    @Composable
    private fun surfaces(notices: SessionNotices) {
        val current by notices.state.collectAsState()
        val shade = ShadeContent("", "", current.shade, Color.White, TextStyle.Default)
        Column {
            Box(Modifier.weight(1f)) {
                shadePanel({ shade }, { 1f }, { it.seq }, {}) { BasicText("shade-${it.seq}") }
            }
            Box(Modifier.weight(1f)) {
                lockSurface(LockScreen(StoryInstant(360L), current.center.lockStack), style) {}
            }
        }
    }

    private fun compare(
        view: ComposeView,
        frame: NoticeFrame,
        snapshot: SessionState,
    ) {
        val notices =
            snapshot.director.notices
                .asReversed()
                .filter { it.context != snapshot.director.focus }
        val ordered = notices.groupBy { it.context }.values.toList()
        val keys = ordered.map { group -> group.map { checkNotNull(it.seq).toLong() shl Int.SIZE_BITS } }
        val lock = frame.center.lockStack
        assertEquals(keys, frame.shade.map { group -> group.map { it.seq } })
        assertEquals(keys.map { it.size }, lock.map { it.count })
        assertEquals(keys.map { it.first() }, lock.map { it.newest.seq })
        assertEquals(keys.flatten().map { "shade-$it" }, view.shellText().filter { it.startsWith("shade-") })
        assertEquals(keys.map { "lock-${it.first()}" }, view.shellNodes().mapNotNull { it.noticeDescription() })
        frame.center.banner?.let { banner ->
            assertEquals(keys.first().first(), banner.seq)
            banners++
        }
        if (keys.size > 1) multi++
        if (keys.any { it.size > 1 }) grouped++
        val expected =
            threads.sumOf { ctx ->
                val read = snapshot.readThrough[ctx.id] ?: 0
                snapshot.view.items(ctx).count { it.seq > read }
            }
        assertEquals(
            expected,
            frame.center.badges.apps.values
                .sum(),
        )
        assertEquals(
            expected,
            frame.center.badges.threads.values
                .sum(),
        )
    }
}
