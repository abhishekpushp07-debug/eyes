package studio.apps.chat

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.GroupMember
import studio.apps.chat.live.groupAppearance
import studio.apps.chat.timeline.Spans
import studio.apps.chat.timeline.mentions
import studio.apps.chat.timeline.styleBody
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Twelve members, four authors, one removed after speaking.
class GroupBehaviourShotsTest {
    private val base = ArtworkEpisode()
    private val player = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    private val members = listOf(player) + List(11) { Contact(ContactId("member-$it"), "Member$it") }
    private val app = AppId("chat")
    private val thread = ThreadDef(base.thread, "Studio", ThreadKind.GROUP, "Studio", app, members.map { it.id })
    private val title = base.titlePack.copy(cast = Cast(members, listOf(thread)))
    private val context = OpContext.InThread(thread.id)
    private val pack =
        EpisodePack(
            base.pack.header,
            listOf(
                Op.Enter(context),
                Op.Say(members[1].id, Body.Text("@Player ready for the walk?")),
                Op.Say(members[1].id, Body.Text("The path is open now.")),
                Op.Say(members[2].id, Body.Text("I left a map on the bench.")),
                Op.Say(player.id, Body.Text("Found it, thanks.")),
                Op.Say(members[3].id, Body.Text("Meet by the crossing.")),
                Op.Sys(SysEvent("group.removed", mapOf("actor" to "Member2", "target" to "Member1"))),
                Op.Say(player.id, Body.Text("On my way.")),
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
    fun playerMentionsAndRemovedSendersUseOriginalPresentation() {
        playing().use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .last(),
                ),
            )
            session.intent(Intent.Focus(context))
            time.advanceUntilIdle()
            session.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            val graph = InstalledChat(session, title, pack)
            val config = ShotConfig.PhoneTall.copy(dark = true)
            graph.capturePassage("live-groupbehaviour", AppRoute(app, thread.id), 5, config) { view ->
                assertTrue(view.chatTexts().any { "Member1" in it && "Member2" in it })
            }
        }
    }

    @Test
    fun theInstalledListMarksAnEarlierUnreadMentionUntilThatMessageIsRead() {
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
            val frame = session.state.value
            val first =
                frame.view
                    .items(context)
                    .first()
                    .seq
            val graph = InstalledChat(session, title, pack)
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            withConversation(content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(app), graph.host) }
            }) { view ->
                view.settleChat(24)

                fun label() = view.chatNodes().mapNotNull { it.chatLabel() }.single { "Studio" in it }
                assertTrue("@Player" in label())
                assertTrue("map" in label())
                session.intent(Intent.Read(thread.id, first, frame.playback))
                time.advanceUntilIdle()
                view.settleChat(24)
                assertFalse("@Player" in label())
                assertTrue("map" in label())
            }
            graph.host.close()
        }
    }

    @Test
    fun messageRunsRetainTheirMentionAndContactAfterRemoval() {
        val roster = List(12) { GroupMember(ContactId("member-$it"), "Member$it", Color.Blue, null) }.toMutableList()
        val player = roster.first().id
        val body = "@Member0"
        val spans = Spans(roster.associate { it.name to it.id }, player, true, "unavailable").collect(body)
        val passage = roster.take(4).map { groupAppearance(it, player, true, true) }
        val removed = roster.removeAt(2)
        assertNull(passage.first().name)
        assertFalse(passage.first().avatar)
        assertEquals(removed, passage[2].member)
        assertEquals(removed.name, passage[2].name)
        assertTrue(spans.mentions(player))
        val middle = groupAppearance(roster.last(), player, false, false)
        assertNull(middle.name)
        assertFalse(middle.avatar)
        val styled = styleBody(body, spans, Color.Blue)
        assertEquals(1, styled.text.spanStyles.size)
    }
}
