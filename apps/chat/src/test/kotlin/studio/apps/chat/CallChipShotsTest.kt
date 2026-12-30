package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.call.LocalCallSlot
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test

/** The chip of a call over a conversation, where the status bar is. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CallChipShotsTest {
    private val sample = ArtworkEpisode()
    private val app = AppId("chat")
    private val me = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    private val peer = Contact(ContactId("visitor"), "Tove Lindqvist-Aaltonen")
    private val chat = ThreadDef(sample.thread, peer.name, ThreadKind.CHAT, peer.name, app, listOf(me.id, peer.id))
    private val title = sample.titlePack.copy(cast = Cast(listOf(me, peer), listOf(chat)))

    @Test
    fun aCallThatWaitsStandsInTheStatusBar() {
        for (scale in listOf(STANDARD, ShotConfig.ACCESSIBLE_FONT)) shoot(scale)
    }

    private fun shoot(scale: Float) {
        val pack = waiting()
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val owner = time.director
            owner.intent(Intent.View(ViewState(route = "app/${app.value}", openThread = chat.id)))
            owner.intent(Intent.Unlock())
            owner.intent(Intent.Focus(OpContext.InThread(chat.id)))
            while (owner.state.value.director.nudge == null) time.advance(SECOND)
            val graph = InstalledChat(owner, title, pack)
            val plugins = Plugins(ChatPlugins.forTitle(title), listOf(ExchangeSheet))
            val phone = PhoneInstallation(owner, title, plugins, time.clock) { graph.services }
            graph.host.use {
                Shot.capture("call-chip", ShotConfig(WIDTH, HEIGHT, dark = true, fontScale = scale)) {
                    StudioTheme(dark = true, reduceMotion = true) {
                        CompositionLocalProvider(LocalCallSlot provides { _, _, _ -> }) {
                            StoryPhone(phone, { null }, emit = {}, leave = {})
                        }
                    }
                }
            }
        }
    }

    /** The story asks him to call, and waits. */
    private fun waiting(): EpisodePack {
        val who = "who" to peer.name
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(peer.id, Body.Text("Saw your light go on."), StoryInstant(NIGHT)),
                Op.Say(peer.id, Body.Text("Call me when you're dry."), StoryInstant(NIGHT)),
                Op.Sys(SysEvent("call.dialing", mapOf("kind" to "voice", who))),
                Op.Sys(SysEvent("call.ended", mapOf(who, "dur" to "6 min 40 sec"))),
                Op.Lock("End", true),
            )
        val hand = JsonObject(mapOf("hand" to JsonPrimitive("call")))
        val dials = ops.indexOfFirst { (it as? Op.Sys)?.event?.kind == "call.dialing" }
        return EpisodePack(sample.pack.header, ops, direction = mapOf("stage.$dials" to hand))
    }

    private companion object {
        const val WIDTH = 360
        const val HEIGHT = 640
        const val STANDARD = 1f
        const val NIGHT = 61L
        const val SECOND = 1_000L
    }
}
