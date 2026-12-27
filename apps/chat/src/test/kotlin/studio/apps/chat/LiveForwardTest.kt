package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.liveConversation
import studio.apps.chat.media.ForwardCard
import studio.apps.chat.media.card
import studio.apps.chat.media.forwardSource
import studio.apps.chat.media.liveAttachment
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.Cast
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class LiveForwardTest {
    private val fixture = MediaSessionFixture()
    private val thread = fixture.cast.threads.single()

    @Test
    fun namedItemsRetainPunctuationAndAmbiguousOrUnrecognizedSourcesStayClosed() {
        val names = Body.Forward("First, 16.02 · Second, 19.31").card()
        assertEquals(listOf("First, 16.02", "Second, 19.31"), assertIs<ForwardCard.Items>(names).titles)
        val bundle = assertIs<ForwardCard.Bundle>(Body.Forward("${thread.written}, 14 messages").card())
        assertEquals(thread, fixture.cast.forwardSource(bundle))
        val ambiguous = Cast(fixture.cast.contacts, listOf(thread, thread))
        assertNull(ambiguous.forwardSource(bundle))
        assertNull(fixture.cast.forwardSource(bundle.copy(sourceName = "missing")))
    }

    @Test
    fun installedAttachmentPreviewsOnlyRevealedLinesAndOpensTheSourceAtLatest() {
        val pack = episode()
        fixture.playing(pack).use { time ->
            val owner = time.director
            open(time)
            val graph = InstalledChat(owner, fixture.title, pack)
            val routes = RecordingDestinations(graph)
            val host = SessionPhoneHost(owner, fixture.title, routes, graph.services) {}
            val rows =
                owner.state.value.view
                    .items(fixture.context)
            val forward = rows.last() as Item.Bubble
            withConversation(content = {
                StudioTheme {
                    liveConversation(host, fixture.thread) {
                        liveAttachment(host, fixture.thread, forward, CARD_WIDTH)
                    }
                }
            }) { view ->
                view.settleChat(SETTLE)
                view.layoutChat()
                val lines = view.chatTexts()
                assertTrue("1 message" in lines)
                assertTrue("First\nSecond" in lines)
                assertTrue(lines.none { "Later" in it })
                view.checkForwardJumps(time, forward, routes, host)
            }
        }
    }

    private fun ComposeView.checkForwardJumps(
        time: MediaSession,
        forward: Item.Bubble,
        routes: RecordingDestinations,
        host: AutoCloseable,
    ) {
        fun jump() = chatNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }

        val owner = time.director
        val retained = jump()
        val initial = AppRoute(thread.host, thread.id, forward.seq.toLong())
        assertTrue(retained())
        assertEquals(listOf(initial), routes.opened)

        owner.intent(Intent.Play(Input.Send))
        time.advanceUntilIdle()
        val latest =
            owner.state.value.view
                .items(fixture.context)
                .last()
                .seq
        assertTrue(latest > forward.seq)
        assertFalse(retained())
        assertEquals(listOf(initial), routes.opened)
        settleChat(SETTLE)
        layoutChat()
        val current = jump()
        assertTrue(current())
        val expected = listOf(initial, initial.copy(at = latest.toLong()))
        assertEquals(expected, routes.opened)

        owner.intent(Intent.Focus(null))
        time.advanceUntilIdle()
        assertFalse(current())
        assertEquals(expected, routes.opened)
        host.close()
        layoutChat()
        assertFalse(current())
        assertEquals(expected, routes.opened)
    }

    private fun open(time: MediaSession) {
        time.director.intent(Intent.SetPace(Pace.INSTANT))
        time.advance(START)
        val notice =
            time.director.state.value.director.notices
                .last()
        time.director.intent(Intent.Unlock(notice))
        time.director.intent(Intent.Focus(fixture.context))
        time.advanceUntilIdle()
    }

    private fun episode(): EpisodePack {
        val original = fixture.pack
        val ops = original.ops
        val sender = ops.filterIsInstance<Op.Say>().first().from
        val ready = ops.filterIsInstance<Op.Say>().first { it.from != sender }
        val message = Op.Say(sender, Body.Text("First\nSecond"))
        val forward = Op.Say(sender, Body.Forward("${thread.written}, 1 message"))
        val later = Op.Say(sender, Body.Text("Later"))
        return EpisodePack(original.header, listOf(ops.first(), message, forward, ready, later, ready, ops.last()))
            .withAssets(false, emptyList())
            .withHashes()
    }

    private companion object {
        const val START = 0L
        const val SETTLE = 24
        const val CARD_WIDTH = 280
    }
}

internal class RecordingDestinations(
    graph: InstalledChat,
) : PhoneNavigator<AppRoute, SurfaceRequest> by graph {
    val opened = mutableListOf<AppRoute>()

    override fun push(route: AppRoute) {
        opened.add(route)
    }
}
