package studio.apps.chat

import androidx.compose.foundation.layout.Column
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.eventRow
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WireEventPillTest {
    private val fixture = MediaSessionFixture()
    private val player =
        fixture.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val context = OpContext.InThread(fixture.thread)

    @Test
    fun eachEmptyEventHasOneVisibleLabelAndOnlyTheUnmatchedRideAddsAPill() {
        val expected =
            listOf(
                "Access requested",
                "Recording started",
                "Recording stopped",
                "This message was deleted",
                "Private message",
                "Email received",
                "Your receipt is ready",
                "Ride updated",
                "Delayed",
                "Arrived",
            )
        val pack = conversation(unlabelledEvents)
        fixture.playing(pack).use { time ->
            time.reveal()
            InstalledChat(time.director, fixture.title, pack).host.use { host ->
                val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
                val route =
                    AppRoute(
                        fixture.cast.threads
                            .single()
                            .host,
                        fixture.thread,
                    )
                withConversation(ChatViewport(height = TALL), content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, host) }
                }) { view ->
                    view.settleChat(FRAMES)
                    val words = view.chatTexts()
                    expected.forEach { line -> assertEquals(SINGLE_ROW, words.count { it == line }, line) }
                }
            }
        }
    }

    @Test
    fun authoredWordsAndLocalizedTemplatesKeepTheirPriority() {
        val words =
            mapOf(
                "chat.event.perm.request" to "{who} demande l’accès",
                "chat.event.private" to "Message privé",
                "chat.event.recorder.on" to "Enregistrement commencé",
                "chat.event.email" to "Courriel reçu",
                LexKeys.CHAT_DELETED to "Message supprimé",
            )
        val title = fixture.title.copy(lexicon = fixture.title.lexicon + words)
        val rows = authoredEvents.mapIndexed { index, event -> Item.Pill(index.inc(), null, event) }
        val deleted = Item.Deleted(rows.size.inc(), null, player)
        fixture.playing().use { time ->
            InstalledChat(time.director, title, fixture.pack).host.use { host ->
                val registry = PillRegistry.standard(host.lex)
                withConversation(content = {
                    StudioTheme(reduceMotion = true) {
                        Column { for (row in rows + deleted) eventRow(row, host, registry, fixture.thread) }
                    }
                }) { view ->
                    assertEquals(
                        listOf(
                            "Jo demande l’accès",
                            "Access requested",
                            "Message privé",
                            "Jo removed the note",
                            "Voice is live",
                            "Authored email",
                            "New event {literal}",
                            "Message supprimé",
                        ),
                        view.chatTexts(),
                    )
                }
            }
        }
    }

    @Test
    fun aDeletedDraftShowsTheLocalizedLabelAndTheAuthoredTime() {
        val words =
            mapOf(
                LexKeys.LIVE_DRAFT_DELETED to "Saisi puis supprimé, {body}",
                LexKeys.LIVE_DRAFT_DELETED_AT to "{time} · {draft}",
            )
        val title = fixture.title.copy(lexicon = fixture.title.lexicon + words)
        val clock = checkNotNull(StoryClock.parse("14:30").getOrNull())
        val stamp = StoryInstant(fixture.pack.header.date, clock)
        val event = SysEvent("draft.deleted", mapOf("text" to "Draft", "at" to "12.05"))
        val authored = Item.Pill(SINGLE_ROW, stamp, event)
        val carried = Item.Pill(authored.seq.inc(), stamp, SysEvent(event.kind, mapOf("text" to "Second")))
        val untimed = Item.Pill(carried.seq.inc(), null, SysEvent(event.kind, mapOf("text" to "Third")))
        val rows = listOf(authored, carried, untimed)
        fixture.playing().use { time ->
            InstalledChat(time.director, title, fixture.pack).host.use { host ->
                val registry = PillRegistry.standard(host.lex)
                withConversation(content = {
                    StudioTheme(reduceMotion = true) {
                        Column { for (row in rows) eventRow(row, host, registry, fixture.thread) }
                    }
                }) { view ->
                    assertEquals(
                        listOf(
                            "12:05 · Saisi puis supprimé, Draft",
                            "14:30 · Saisi puis supprimé, Second",
                            "Saisi puis supprimé, Third",
                        ),
                        view.chatTexts(),
                    )
                }
            }
        }
    }

    private fun conversation(events: List<SysEvent>): EpisodePack {
        val ops = listOf(Op.Enter(context)) + events.map { Op.Sys(it) } + Op.Say(player, Body.Text("Continue"))
        return EpisodePack(fixture.pack.header, ops + Op.Lock("Finished", endsEpisode = true))
    }

    private fun MediaSession.reveal() {
        director.intent(Intent.SetPace(Pace.INSTANT))
        advanceUntilIdle()
        director.intent(Intent.Unlock())
        director.intent(Intent.Focus(context))
        advanceUntilIdle()
    }

    private companion object {
        const val FRAMES = 24
        const val SINGLE_ROW = 1
        const val TALL = 960

        val unlabelledEvents =
            listOf(
                SysEvent("perm.request"),
                SysEvent("recorder.on"),
                SysEvent("recorder.off"),
                SysEvent("msg.deleted"),
                SysEvent("msg.private"),
                SysEvent("email"),
                SysEvent("email", mapOf("body" to "Your receipt is ready")),
                SysEvent("ride.update", mapOf("who" to "Other", "status" to "Delayed")),
                SysEvent("ride.shared", mapOf("who" to "Driver", "status" to "Waiting")),
                SysEvent("ride.update", mapOf("who" to "Driver", "status" to "Arrived")),
                SysEvent("ride.update", mapOf("who" to "Driver", "status" to " ")),
            )

        val authoredEvents =
            listOf(
                SysEvent("perm.request", mapOf("who" to "Jo")),
                SysEvent("perm.request"),
                SysEvent("msg.private"),
                SysEvent("msg.deleted", mapOf("label" to "Jo removed the note", "text" to "Hidden")),
                SysEvent("recorder.on", mapOf("label" to " ", "text" to "Voice is live")),
                SysEvent("email", mapOf("body" to "Authored email")),
                SysEvent("future", mapOf("text" to "New event {literal}")),
                SysEvent("future"),
            )
    }
}
