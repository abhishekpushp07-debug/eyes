package studio.engine

import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An old conversation is read in the files. The page read last belongs to the save, like the place in a chat. */
@Suppress("MagicNumber") // Rows, minutes and pixels of an invented conversation.
internal class OldChatPlaceTest {
    private val files = AppDef(AppId("drawer"), "files", "Records")
    private val season = SeasonDef(SeasonId("s1"), "", listOf(EpisodeRef(EpisodeId("e1"), 1, "")))
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = listOf(season), apps = listOf(files))
    private val date = StoryDate(2024, 1, 1)
    private val clerk = Contact(ContactId("clerk"), "Clerk")
    private val me = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
    private val old = ThreadDef(ThreadId("old"), "Last year", ThreadKind.ARCHIVE, "Last year", AppId("chat"))
    private val chat =
        ThreadDef(
            ThreadId("desk"),
            "Desk",
            ThreadKind.CHAT,
            "Desk",
            AppId("chat"),
            listOf(me.id, clerk.id),
            preexisting = true,
        )

    /** Rows -8 to -5 are last year's, -4 to -1 stand above the first message of today. */
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(me, clerk), listOf(old, chat)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            seeds =
                SeedHistory(
                    List(8) {
                        val thread = if (it < 4) old.id else chat.id
                        SeedEntry(it - 8L, thread, StoryInstant(date, StoryClock(it)), clerk.id, "Entry $it")
                    },
                ),
        )
    private val pack =
        EpisodePack(
            PackHeader(manifest.id, season.id, 1, "", date, ""),
            listOf(
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(clerk.id, Body.Text("Today")),
                Op.Ask(0),
                Op.Lock("End", true),
            ),
            listOf(InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("A")))),
        )

    private fun playing(check: (SaveRig, TitleSession) -> Unit) =
        SaveRig(
            AtomicStore(MemoryFileSpace()),
            manifest.id,
            SamplePacks { _, _ -> title to pack },
        ).use { rig -> check(rig, rig.open()) }

    private fun SaveRig.look(
        session: TitleSession,
        context: OpContext?,
        vararg places: Intent.Scroll,
    ) {
        for (intent in listOf(Intent.Unlock(), Intent.Focus(context)) + places) {
            session.intent(intent)
            time.advance(60_000)
        }
    }

    private fun TitleSession.at(
        thread: ThreadId,
        row: Int,
    ) = Intent.Scroll(thread, ScrollAnchor(row, 12), state.value.playback, 40)

    @Test
    fun thePageReadLastOutlivesARestart() =
        playing { rig, session ->
            rig.look(session, OpContext.InApp(files.id), session.at(old.id, -8), session.at(old.id, -6))
            assertEquals(mapOf(old.id to ScrollAnchor(-6, 12)), session.state.value.viewState.scroll)
            assertTrue(session.journal.inputs.isEmpty(), "Reading is no move of the story")
            rig.close(session)
            assertEquals(
                ScrollAnchor(-6, 12),
                rig
                    .open()
                    .state.value.viewState.scroll[old.id],
            )
        }

    @Test
    fun onlyAnOpenConversationThatIsOverHasAPlaceInTheFiles() =
        playing { rig, session ->
            val place = session.at(old.id, -6)
            rig.look(session, OpContext.InThread(chat.id))
            rig.look(session, null, place)
            rig.look(
                session,
                OpContext.InApp(files.id),
                session.at(chat.id, -2),
                session.at(old.id, -9),
                session.at(old.id, -3),
                place.copy(playback = place.playback.dec()),
                place.copy(rowHeight = 12),
            )
            assertEquals(emptyMap(), session.state.value.viewState.scroll)
            rig.look(session, OpContext.InApp(files.id), place)
            assertEquals(setOf(old.id), session.state.value.viewState.scroll.keys)
        }
}
