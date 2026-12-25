package studio.apps.chat

import androidx.compose.foundation.layout.Column
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.PillContent
import studio.apps.chat.timeline.systemPill
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.membershipText
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ShotConfig
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MembershipPillsShotsTest {
    @Test
    fun allSixPillsUseStructuredNamesAndTitleLanguage() {
        val keys =
            listOf(
                LexKeys.CHAT_MEMBER_CREATED,
                LexKeys.CHAT_MEMBER_ADDED,
                LexKeys.CHAT_MEMBER_ADDED_YOU,
                LexKeys.CHAT_MEMBER_REMOVED,
                LexKeys.CHAT_MEMBER_LEFT,
                LexKeys.CHAT_MEMBER_JOINED,
            )
        val words = Lexicon(keys.associateWith { "{actor} $it" })
        val lines = pack.ops.filterIsInstance<Op.Sys>().map { checkNotNull(title.cast.membershipText(it.event, words)) }
        withConversation(content = {
            StudioTheme(dark = false, reduceMotion = true) {
                Column { lines.forEach { systemPill(PillContent(it)) } }
            }
        }) { view ->
            assertEquals(6, view.chatTexts().size)
            assertEquals(keys.map { "Rae $it" }, view.chatTexts())
        }
    }

    private val base = ArtworkEpisode()
    private val player = Contact(ContactId("player"), "Alex", kind = ContactKind.ME)
    private val creator = Contact(ContactId("creator"), "Rae", aliases = listOf("R."))
    private val guest = Contact(ContactId("guest"), "Jo")
    private val phone = Contact(ContactId("other"), "+1 234567", kind = ContactKind.UNKNOWN_NUMBER)
    private val members = listOf(player, creator, guest, phone)
    private val host = AppId("chat")
    private val thread = ThreadDef(base.thread, "Studio", ThreadKind.GROUP, "Studio", host, members.map { it.id })
    private val title = base.titlePack.copy(cast = Cast(members, listOf(thread)))
    private val context = OpContext.InThread(thread.id)

    @Test
    fun missingAndAnonymousContactsNeverRevealNumbersOrTheRawLine() {
        val fields = mapOf("actor" to phone.id.value, "target" to "missing", "label" to "Secret")
        val event = SysEvent("group.added", fields)
        val hidden = "•••• added ••••"
        assertEquals(hidden, title.cast.membershipText(event, Lexicons.defaults))
        assertEquals(hidden, title.cast.membershipText(SysEvent("group.added", emptyMap()), Lexicons.defaults))
        assertNull(title.cast.membershipText(SysEvent("other", fields), Lexicons.defaults))
    }

    private fun groupEvent(
        kind: String,
        vararg names: Pair<String, String>,
    ): Op.Sys = Op.Sys(SysEvent("group.$kind", names.toMap() + ("label" to "Discard this line")))

    private val pack =
        EpisodePack(
            base.pack.header,
            listOf(
                Op.Enter(context),
                Op.Say(creator.id, Body.Text("Welcome to the studio.")),
                groupEvent("created", "who" to "R.", "members" to "Rae"),
                groupEvent("added", "actor" to "Rae", "target" to "guest"),
                groupEvent("added", "actor" to "+91 ••••• ••001 R.", "target" to "you"),
                groupEvent("removed", "actor" to "R.", "target" to "Jo"),
                groupEvent("left", "who" to "Rae"),
                groupEvent("joined", "who" to "R."),
                Op.Say(player.id, Body.Text("Thanks.")),
                Op.Lock("Done", true),
            ),
        )

    private fun playing(): MediaSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    @Test
    fun installedMembershipUsesThePlayerAndResolvedCastNames() {
        val expected =
            listOf(
                "Rae created the group",
                "Rae added Jo",
                "Rae added you",
                "Rae removed Jo",
                "Rae left",
                "Rae joined using the invite link",
            )
        playing().use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            val notice =
                session.state.value.director.notices
                    .last()
            session.intent(Intent.Unlock(notice))
            session.intent(Intent.Focus(context))
            time.advanceUntilIdle()
            val graph = InstalledChat(session, title, pack)
            graph.capturePassage("chat-membership", AppRoute(host, thread.id), 1, ShotConfig.PhoneTall) { view ->
                val labels = view.chatTexts()
                assertEquals(expected.sorted(), labels.filter { it in expected }.sorted())
                assertTrue(labels.none { "Discard this line" in it })
            }
        }
    }
}
