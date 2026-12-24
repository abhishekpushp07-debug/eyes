package studio.surfaces.search

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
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
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SeededSearchTest {
    private val player = Contact(ContactId("self"), "Player", kind = ContactKind.ME)
    private val sender = Contact(ContactId("host"), "Host")
    private val chat = ThreadId("lobby")
    private val archive = ThreadId("old")
    private val date = StoryDate(YEAR, FIRST, FIRST)
    private val at = StoryInstant(date, StoryClock(NOON))
    private val manifest = TitleManifest(TitleId("sample"), "Desk", FIRST, FIRST, seasons = emptyList())

    @Test
    fun anExistingChatsFirstMessageOpensByItsNegativeKeyButAnArchiveStaysHidden() {
        val title = title()
        playing(title).use { run ->
            val session = run.director
            val jumps = mutableListOf<Pair<ThreadId, Long>>()
            val page = SearchResults(session, SearchSurface { thread, seq -> jumps.add(thread to seq) })
            PhoneSearch(session, title).use { index ->
                verifyTime(index)
                page.change(TERM, SearchScope(), START)
                runBlocking {
                    assertTrue(page.refresh(SearchState.DEBOUNCE_MS) { index.lookup(it, session.state.value) })
                }
                val match = page.rows.single()
                assertEquals(VISIBLE, match.address.seq)
                assertTrue(page.open(match))
                page.restore()
                val before = session.state.value.playback
                session.intent(Intent.StartEpisode(FIRST))
                session.intent(Intent.Unlock())
                run.advanceUntilIdle()
                assertTrue(session.state.value.playback != before)
                assertFalse(page.open(match))
                assertEquals(listOf(chat to VISIBLE), jumps)
            }
        }
    }

    private fun verifyTime(index: PhoneSearch) =
        runBlocking {
            val hidden = at + PREVIOUS_DAY
            assertEquals(listOf(date), index.days())
            assertEquals(INDEX, index.countBetween(hidden, hidden))
            assertEquals(FIRST, index.countBetween(at, at))
            var published = false
            launch(start = CoroutineStart.UNDISPATCHED) {
                cancel()
                index.days()
                published = true
            }.join()
            assertFalse(published)
        }

    @Test
    fun theSameFileGrantRevealsTheArchivedWordItsDateAndItsCount() {
        checkArchive(FileVisibility.Granted(PinId("later"), SeasonId("s")))
        checkArchive(FileVisibility.Always)
    }

    private fun checkArchive(gate: FileVisibility) {
        val title = title(gate)
        playing(title).use { run ->
            PhoneSearch(run.director, title).use { index ->
                val earlier = at + PREVIOUS_DAY
                val visible = gate == FileVisibility.Always
                val days = if (visible) listOf(earlier.date, date) else listOf(date)
                val count = if (visible) FIRST else INDEX
                assertEquals(days, runBlocking { index.days() })
                assertEquals(count, index.countBetween(earlier, earlier))
                assertEquals(count, index.query(TERM, thread = archive).size)
                assertEquals(count, index.query("", earlier, earlier).size)
                assertEquals(count.inc(), index.countBetween(earlier, at))
            }
        }
    }

    @Test
    fun archiveSearchOpensTheGrantedFileByItsExactAddressAndCannotReuseTheGrant() {
        val title = title(FileVisibility.Always)
        playing(title).use { run ->
            val session = run.director
            val jumps = mutableListOf<Pair<ThreadId, Long>>()
            val page = SearchResults(session, SearchSurface { thread, seq -> jumps.add(thread to seq) })
            PhoneSearch(session, title).use { index ->
                page.change(TERM, SearchScope(thread = archive), START)
                runBlocking {
                    assertTrue(page.refresh(SearchState.DEBOUNCE_MS) { index.lookup(it, session.state.value) })
                }
                val hit = page.rows.single()
                assertEquals("Paper", hit.conversation)
                assertTrue(page.open(hit))
                page.restore()
                session.intent(Intent.SetPace(Pace.NORMAL))
                run.advanceUntilIdle()
                assertFalse(page.open(hit))
                assertEquals(listOf(archive to HIDDEN), jumps)
            }
        }
    }

    @Test
    fun aSharedConversationKeepsItsLiveReplyAndReleasesOnlyUniqueFileAddresses() {
        val locked = FileVisibility.Granted(PinId("later"), SeasonId("s"))
        verifyShared(title(locked, kind = ThreadKind.CHAT), false)
        verifyShared(title(FileVisibility.Always, kind = ThreadKind.CHAT, duplicate = true), false)
        verifyShared(title(FileVisibility.Always, kind = ThreadKind.CHAT), true)
    }

    private fun verifyShared(
        title: TitlePack,
        released: Boolean,
    ) {
        playing(title, live = true).use { run ->
            val session = run.director
            val page = SearchResults(session, SearchSurface { _, _ -> error("Unexpected navigation") })
            PhoneSearch(session, title).use { index ->
                val past = at + PREVIOUS_DAY
                val expected = if (released) FIRST else INDEX
                assertEquals(expected.inc(), runBlocking { index.days() }.size)
                assertEquals(expected, index.countBetween(past, past))
                assertEquals(expected, index.query("", past, past).size)
                assertEquals(expected.inc(), index.query(TERM, thread = archive).size)
                page.change(TERM, SearchScope(thread = archive), START)
                runBlocking {
                    assertTrue(page.refresh(SearchState.DEBOUNCE_MS) { index.lookup(it, session.state.value) })
                }
                assertEquals(expected.inc(), page.rows.size)
                assertTrue(page.rows.single { it.address.seq > START }.conversation != "Paper")
                if (released) assertEquals("Paper", page.rows.single { it.address.seq == HIDDEN }.conversation)
            }
        }
    }

    private fun playing(
        title: TitlePack,
        live: Boolean = false,
    ): VirtualDirector<TitleSession, SessionState> {
        val header = PackHeader(manifest.id, SeasonId("s"), FIRST, "", date, "")
        val options = listOf(OptionDef("Done"))
        val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, options)
        val ops =
            buildList {
                if (live) {
                    add(Op.Enter(OpContext.InThread(archive)))
                    add(Op.Say(sender.id, Body.Text(TERM), at))
                }
                add(Op.Ask(INDEX))
                add(Op.Lock("", true))
            }
        val pack = EpisodePack(header, ops, listOf(ask))
        return VirtualDirector(
            { scope, time ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, time, dispatcher = dispatcher)
            },
            { it.state },
        ).also { run ->
            val session = run.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            val focus = OpContext.InThread(if (live) archive else chat)
            session.intent(Intent.Focus(focus))
            run.advanceUntilIdle()
            val ready = session.state.value
            assertEquals(SessionStatus.PLAYING, ready.status)
            assertEquals(focus, ready.director.focus)
            assertEquals(DirectorMode.IDLE, ready.director.mode)
            if (live) {
                val rows = ready.view.items(focus).filterIsInstance<Item.Bubble>()
                val delivered = rows.single { it.seq > INDEX }
                assertEquals(Body.Text(TERM), delivered.body)
            }
        }
    }

    private fun directory(
        gate: FileVisibility,
        duplicate: Boolean,
    ): FileDirectory {
        val details = FileDetails("box", "Paper", date)
        val file = FileDef(AssetId("old"), details, FileContent.OldChat(archive), gate)
        val files = if (duplicate) listOf(file, file.copy(id = AssetId("copy"))) else listOf(file)
        return FileDirectory(listOf(FileFolder("box", "Box")), files)
    }

    private fun title(
        gate: FileVisibility? = null,
        kind: ThreadKind = ThreadKind.ARCHIVE,
        duplicate: Boolean = false,
    ): TitlePack {
        val host = AppId("chat")
        val members = listOf(sender.id)
        val room = ThreadDef(chat, "Lobby", ThreadKind.CHAT, "Lobby", host, members, preexisting = true)
        val old = ThreadDef(archive, "Old", kind, "Old", host, members, preexisting = kind == ThreadKind.CHAT)
        val cast = Cast(listOf(player, sender), listOf(room, old))
        val past = SeedEntry(HIDDEN, archive, at + PREVIOUS_DAY, sender.id, TERM)
        val shown = SeedEntry(VISIBLE, chat, at, sender.id, TERM)
        val seeds = SeedHistory(listOf(past, shown))
        return TitlePack(
            manifest,
            cast,
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            seeds = seeds,
            files = gate?.let { directory(it, duplicate) },
        )
    }

    private companion object {
        const val YEAR = 2024
        const val NOON = 720
        const val FIRST = 1
        const val INDEX = 0
        const val VISIBLE = -1L
        const val HIDDEN = -2L
        const val PREVIOUS_DAY = -1_440L
        const val START = 0L
        const val TERM = "bell"
    }
}
