package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ChannelFixture.Companion.ONA_TEXTS
import studio.apps.chat.ChannelFixture.Companion.TOVE
import studio.apps.chat.ChannelFixture.Companion.TOVE_CHAT
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.MessageInfo
import studio.apps.chat.live.alsoTold
import studio.apps.chat.live.messageInfo
import studio.apps.chat.live.messageTime
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.LedgerTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.Told
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneNavigator
import studio.ui.phone.shell.PhoneTools
import studio.ui.phone.shell.StoryPhone
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals

/** He writes the hour to three people. Tove answers with the same hour, and Rask reads along in her chat. */
@Suppress("MagicNumber") // Ops of the small evening, counted.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AlsoToldTest {
    private val base = ChannelFixture()
    private val player =
        base.title.cast.contacts
            .first()
            .id
    private val title =
        base.title.cast.let { cast ->
            val chat = ThreadDef(RASK_CHAT, "Rask", ThreadKind.CHAT, "Rask", AppId("chat"), listOf(player, RASK))
            base.title.copy(cast = Cast(cast.contacts + Contact(RASK, "Rask"), cast.threads + chat))
        }
    private val rows =
        listOf(
            Told(HOUR, TOVE, "nine", 1, by = player, on = TOVE_CHAT),
            Told(HOUR, RASK, "nine", 1, by = player, on = TOVE_CHAT, watch = "lamp"),
            Told(HOUR, player, "nine", 2, by = TOVE, on = TOVE_CHAT),
            Told(HOUR, RASK, "ten", 4, by = player, on = RASK_CHAT),
            Told(HOUR, ContactId("ona"), "half", 6, by = player, on = ONA_TEXTS),
        )
    private val pack =
        EpisodePack(
            base.pack.header,
            listOf(
                Op.Enter(OpContext.InThread(TOVE_CHAT)),
                Op.Say(player, Body.Text(MINE), StoryInstant(1_100L)),
                Op.Say(TOVE, Body.Text(HERS), StoryInstant(1_101L)),
                Op.Enter(OpContext.InThread(RASK_CHAT)),
                Op.Say(player, Body.Text("Ten, by the gate."), StoryInstant(1_102L)),
                Op.Enter(OpContext.InThread(ONA_TEXTS)),
                Op.Say(player, Body.Text("Half past nine."), StoryInstant(1_105L)),
                // He never sends it, so the evening goes on: at its end the chats belong to nobody.
                Op.Say(player, Body.Text("Good night."), StoryInstant(1_300L)),
                Op.Lock("End", true),
            ),
            direction = mapOf(LedgerTable.TABLE.run { name to encode(LedgerTable(rows)) }),
        ).withAssets(false, emptyList()).withHashes()
    private val pushed = mutableListOf<AppRoute>()

    /** Tove's chat, with the first message sent. */
    private fun evening(look: (MediaSession, AppPluginHost, @Composable () -> Unit) -> Unit) =
        started(title, pack, Pace.INSTANT).use { time ->
            time.sendIn(TOVE_CHAT)
            val graph = InstalledChat(time.director, title, pack)
            val routes =
                object : PhoneNavigator<AppRoute, SurfaceRequest> by graph {
                    override fun push(route: AppRoute) {
                        pushed += route
                    }
                }
            val host = SessionPhoneHost(time.director, title, routes, graph.services) {}
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            look(time, host) { plugin.Screen(AppRoute(AppId("chat"), TOVE_CHAT), host) }
        }

    private fun MediaSession.sendIn(thread: ThreadId) {
        focus(thread)
        advanceUntilIdle()
        director.intent(Intent.Play(Input.Send))
        advanceUntilIdle()
        focus(TOVE_CHAT)
        advanceUntilIdle()
    }

    private fun ComposeView.page(message: String) {
        settleChat(SETTLED)
        SemanticDriver(this).hold(message)
        settleChat(SETTLED)
        SemanticDriver(this).tap("Message info")
        settleChat(SETTLED)
    }

    private fun ComposeView.rows(): List<String> =
        chatTexts().dropWhile { it != TITLE }.takeWhile { it == TITLE || " · 18:" in it }

    @Test
    fun hisOtherMessagesStandThereOnceTheyAreSentAndATapGoesThere() =
        evening { time, _, screen ->
            withConversation(content = { StudioTheme { screen() } }) { view ->
                view.page(MINE)
                assertEquals(emptyList(), view.rows(), "there is no second one yet")
                time.sendIn(RASK_CHAT)
                view.settleChat(SETTLED)
                assertEquals(listOf(TITLE, "Rask · 18:22"), view.rows())
                time.sendIn(ONA_TEXTS)
                view.settleChat(SETTLED)
                assertEquals(listOf(TITLE, "Rask · 18:22", "Ona · 18:25"), view.rows())
                SemanticDriver(view).tap("Ona · 18:25")
                view.settleChat(SETTLED)
                val sent =
                    time.director.state.value.view
                        .items(OpContext.InThread(ONA_TEXTS))
                        .single()
                assertEquals(listOf(AppRoute(AppId("sms"), ONA_TEXTS, sent.seq.toLong())), pushed)
                assertEquals(emptyList(), view.rows(), "the page is shut when he comes back")
            }
        }

    /** The script says Rask, and the phone in his hand has saved her as somebody else. Mounted as the app mounts it. */
    @Test
    fun aChatIsCalledAsThePhoneInHandCallsIt() {
        val his = Device(PhoneId("red"), player, title.cast.threads.map { it.id }, names = mapOf(RASK to "Aunt R."))
        val phones = PhonesTable.TABLE.run { mapOf(name to encode(PhonesTable(listOf(Device(BLUE, TOVE), his)))) }
        val written = title.copy(tables = phones)
        val held = PhoneTurns.TABLE.run { mapOf(name to encode(PhoneTurns(his.id, player))) }
        val story = pack.withTables(held).withHashes()
        started(written, story, Pace.INSTANT).use { time ->
            for (chat in listOf(TOVE_CHAT, RASK_CHAT, ONA_TEXTS)) time.sendIn(chat)
            time.director.intent(Intent.View(ViewState(route = "app/chat", openThread = TOVE_CHAT)))
            time.advanceUntilIdle()
            val graph = InstalledChat(time.director, written, story)
            val install = { shown: TitlePack -> Plugins(ChatPlugins.forTitle(shown), listOf(ExchangeSheet)) }
            val phone = PhoneInstallation(time.director, written, install, PhoneTools(time.clock)) { graph.services }
            val screen = @Composable { StudioTheme { StoryPhone(phone, { null }, emit = {}, leave = {}) } }
            withConversation(content = screen) { view ->
                view.page(MINE)
                assertEquals(listOf(TITLE, "Aunt R. · 18:22", "Ona · 18:25"), view.rows())
            }
        }
    }

    @Test
    fun onHerMessageThereIsNothingOfTheKind() =
        evening { time, _, screen ->
            time.sendIn(RASK_CHAT)
            withConversation(content = { StudioTheme { screen() } }) { view ->
                view.page(HERS)
                assertEquals(1, view.chatTexts().count { it.startsWith("Sent ") })
                assertEquals(emptyList(), view.rows())
            }
        }

    @Test
    fun theSheetWithTwoRows() =
        evening { time, host, _ ->
            time.sendIn(RASK_CHAT)
            time.sendIn(ONA_TEXTS)
            val mine =
                time.director.state.value.view
                    .items(OpContext.InThread(TOVE_CHAT))
                    .first() as Item.Bubble
            val message = MessageTarget(TOVE_CHAT, mine.seq.toLong())
            val tall = ShotConfig.PhoneTall
            for (config in listOf(tall, tall.copy(dark = true), ShotConfig.PhoneSmall.copy(fontScale = LARGE))) {
                Shot.capture("also-told", config) {
                    StudioTheme(dark = config.dark, reduceMotion = true) {
                        OverlayHost(sheet(host, message, mine), onDismiss = {}) {}
                    }
                }
            }
        }

    private fun sheet(
        host: AppPluginHost,
        message: MessageTarget,
        mine: Item.Bubble,
    ) = BottomSheet(host.lex.text(LexKeys.LIVE_MENU_INFO)) {
        val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
        chatSheetBody {
            Column {
                messageInfo(message, MessageInfo("Me", mine.messageTime, Receipt.READ), host.lex, style) {}
                alsoTold(host, message, style) {}
            }
        }
    }

    private companion object {
        const val LARGE = ShotConfig.ACCESSIBLE_FONT
        val HOUR = FactId("hour")
        val RASK = ContactId("rask")
        val RASK_CHAT = ThreadId("rask-chat")
        val BLUE = PhoneId("blue")
        const val MINE = "Nine, by the pump."
        const val HERS = "Nine it is."
        const val TITLE = "Also written to"
        const val SETTLED = 30
    }
}
