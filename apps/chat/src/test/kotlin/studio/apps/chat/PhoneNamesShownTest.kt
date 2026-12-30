// A synthetic conversation on a fixed mdpi phone.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.phone.Phones
import studio.engine.phone.on
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.kernel.Lexicon
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** One person writes to two phones, and each has saved them under a name of its own. The script says "Artist". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class PhoneNamesShownTest {
    private val sample = ArtworkEpisode()
    private val people = sample.titlePack.cast.contacts
    private val me = people.single { it.kind == ContactKind.ME }
    private val other = people.single { it.id != me.id }
    private val host =
        sample.titlePack.cast.threads
            .single()
            .host
    private val names = mapOf("red" to "Uncle", "blue" to "A. Long, Shop")
    private val chats = names.mapValues { (phone, _) -> talk(phone, ThreadKind.CHAT, other.name) }
    private val groups = names.mapValues { (phone, _) -> talk(phone, ThreadKind.GROUP, "Weekend") }
    private val title =
        sample.titlePack.copy(
            cast = Cast(people, chats.values + groups.values),
            tables =
                PhonesTable.TABLE.run {
                    val phones =
                        names.map { (phone, name) ->
                            val own = listOf(chats, groups).map { it.getValue(phone).id }
                            Device(PhoneId(phone), me.id, own, names = mapOf(other.id to name))
                        }
                    mapOf(this.name to encode(PhonesTable(phones)))
                },
        )
    private val hello = Op.Say(other.id, Body.Text("Hello there"), StoryInstant(700))
    private val missed = Op.Sys(SysEvent("call.missed", mapOf("who" to other.name, "n" to "1")), StoryInstant(700))

    /** Every conversation belongs to one phone, and the script heads it with its own name for the person. */
    private fun talk(
        phone: String,
        kind: ThreadKind,
        title: String,
    ) = ThreadDef(
        ThreadId("$phone-${kind.name.lowercase()}"),
        "$phone/$title",
        kind,
        title,
        host,
        listOf(me.id, other.id),
    )

    @Test
    fun onePersonHasTheNameOfThePhoneInHandInAllSixPlaces() {
        for ((phone, name) in names) {
            val chat = chats.getValue(phone)
            shown(chat, hello, open = false) { view, _ -> view.checkNames("the notice", name) }
            shown(chat, missed, open = false) { view, _ -> view.checkNames("the call", name) }
            shown(chat, hello, open = true) { view, words ->
                view.checkNames("the header", name)
                SemanticDriver(view).tap(name)
                view.settleChat(36)
                view.checkNames("the page of the contact", name, times = 2)
                view.back()
                view.reply(words)
                view.checkNames("the header and the quote", name, times = 2)
                view.back()
                view.checkNames("the list", name)
            }
        }
    }

    /** A title that the writer chose stays. Only the person in front of the line is called what this phone calls him. */
    @Test
    fun aGroupKeepsItsTitleAndNamesWhoWroteLast() {
        for ((phone, name) in names) {
            shown(groups.getValue(phone), hello, open = true) { view, _ ->
                view.back()
                view.checkNames("the list", name.substringBefore(' ') + ": ")
                assertTrue(view.visibleLabels().any { "Weekend" in it })
            }
        }
    }

    private fun ComposeView.checkNames(
        place: String,
        name: String,
        times: Int = 1,
    ) {
        val labels = visibleLabels()
        assertEquals(times, labels.count { name in it }, "$place: $labels")
        assertTrue(labels.none { other.name in it }, "$place: $labels")
    }

    private fun ComposeView.reply(words: Lexicon) {
        val reply = words.text(LexKeys.LIVE_REPLY_ACTION)
        val actions = messageNode("Hello there").config[SemanticsActions.CustomActions]
        assertTrue(actions.single { it.label == reply }.action())
        settleChat(36)
    }

    private fun ComposeView.back() {
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        settleChat(36)
    }

    /** The phone lies in the hand as the app mounts it: the session keeps the written title, the screens get its own. */
    private fun shown(
        chat: ThreadDef,
        event: Op,
        open: Boolean,
        check: (ComposeView, Lexicon) -> Unit,
    ) {
        val phone = names.keys.single { chat.id.value.startsWith(it) }
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(chat.id)),
                event,
                Op.Say(me.id, Body.Text("Answer")),
                Op.Lock("Finished", true),
            )
        val turns = PhoneTurns.TABLE.run { mapOf(this.name to encode(PhoneTurns(PhoneId(phone), me.id))) }
        val pack = EpisodePack(sample.pack.header, ops).withTables(turns).withHashes()
        playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            if (open) {
                session.intent(Intent.View(ViewState(route = "app/${host.value}", openThread = chat.id)))
                session.intent(
                    Intent.Unlock(
                        session.state.value.director.notices
                            .single(),
                    ),
                )
                time.advanceUntilIdle()
            }
            time.mount(pack, check)
        }
    }

    private fun playing(pack: EpisodePack): MediaSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    private fun MediaSession.mount(
        pack: EpisodePack,
        check: (ComposeView, Lexicon) -> Unit,
    ) {
        val shown = title.on(checkNotNull(Phones.inHand(director.state.value)).phone)
        val graph = InstalledChat(director, shown, pack)
        val plugins = Plugins(ChatPlugins.forTitle(shown), listOf(ExchangeSheet))
        val installed = PhoneInstallation(director, shown, plugins, clock) { graph.services }
        graph.host.use { host ->
            withConversation(ChatViewport(412, 915), {
                StudioTheme(shown.manifest.phone, reduceMotion = true) {
                    StoryPhone(installed, { null }, emit = {}, leave = {})
                }
            }) { view ->
                view.settleChat(36)
                check(view, host.lex)
            }
        }
    }
}
