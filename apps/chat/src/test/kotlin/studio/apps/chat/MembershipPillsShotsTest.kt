package studio.apps.chat

import androidx.compose.foundation.layout.Column
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.thread.MembershipKind
import studio.apps.chat.thread.MembershipLine
import studio.apps.chat.thread.MembershipWords
import studio.apps.chat.thread.membership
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
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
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
        val entries = MembershipKind.entries.associate { it.name to "{actor} ${it.name} {target}" }
        val words = MembershipWords(Lexicon(entries)) { it.name }
        val events = MembershipKind.entries.map { MembershipLine(it, "Sender", "Member") }
        withConversation(content = {
            StudioTheme(dark = false, reduceMotion = true) {
                Column { events.forEach { systemPill(PillContent(words.text(it))) } }
            }
        }) { view ->
            assertEquals(6, view.chatTexts().size)
            assertEquals(events.map { "Sender ${it.kind.name} Member" }, view.chatTexts())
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
        val hidden = MembershipLine(MembershipKind.ADDED, "••••", "••••")
        assertEquals(hidden, title.cast.membership(event))
        assertEquals(hidden, title.cast.membership(SysEvent("group.added", emptyMap())))
        assertNull(title.cast.membership(SysEvent("other", fields)))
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
                groupEvent("added", "actor" to "creator", "target" to "Alex"),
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
