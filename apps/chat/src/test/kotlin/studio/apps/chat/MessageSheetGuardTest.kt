package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The fixture has a delayed incoming row followed by a ready outgoing line.
class MessageSheetGuardTest {
    @Test
    fun aPhysicalTapAndRetainedSendDoNotReachThroughMessageInfo() {
        val episode = MediaSessionFixture()
        val pack = exchange(episode.pack)
        episode.playing(pack).use { time ->
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            val notice =
                time.director.state.value.director.notices
                    .last()
            time.director.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            val graph = InstalledChat(time.director, episode.title, pack)
            val route =
                AppRoute(
                    episode.cast.threads
                        .single()
                        .host,
                    episode.thread,
                )
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            withConversation(ChatViewport(scale = 1.3f), content = {
                StudioTheme { plugin.Screen(route, graph.host) }
            }) { view ->
                view.settleChat(30)
                view.layoutChat()
                val before =
                    time.director.state.value.view
                        .items(episode.context)
                view.trySendThroughInfo()
                time.advanceUntilIdle()
                view.layoutChat()
                assertEquals(
                    before,
                    time.director.state.value.view
                        .items(episode.context),
                )
                assertEquals(0, graph.cues.count { it == "ui.send" })
            }
        }
    }

    private fun exchange(base: EpisodePack): EpisodePack {
        val at = StoryInstant(base.header.date, StoryClock(0)) + 1441L
        val event = SysEvent("msg.delayed", mapOf("n" to "1", "typed" to "23.59"))
        val sender = (base.ops[3] as Op.Say).from
        val incoming = Op.Say(sender, Body.Text("Sample"), at)
        val ops = listOf(base.ops.first(), Op.Sys(event, at), incoming, base.ops[4], base.ops.last())
        return EpisodePack(base.header, ops).withAssets(false, emptyList()).withHashes()
    }

    private fun ComposeView.trySendThroughInfo() {
        val send = chatNodes().single { it.chatLabel() == "Send" }
        val held = assertNotNull(send.config[SemanticsActions.OnClick].action)
        val center = send.boundsInRoot.center
        val driver = SemanticDriver(this)
        driver.hold("Sample")
        settleChat(24)
        layoutChat()
        driver.tap("Message info")
        settleChat(24)
        layoutChat()
        assertTrue(chatTexts().any { "23:59" in it })
        assertTrue(chatTexts().any { "00:01" in it })
        if (held()) settleChat(1)
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, center.x, center.y, 0)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
            settleChat(1)
        }
        settleChat(30)
    }
}
