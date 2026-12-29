package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.putJsonArray
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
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
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FileBookmarksTest {
    private val files = AppDef(AppId("archive"), "files", "Records")
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(files))
    private val date = StoryDate(YEAR, ONE, ONE)
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", date, "")
    private val sender = Contact(ContactId("sender"), "A")
    private val me = Contact(ContactId("self"), "B", kind = ContactKind.ME)
    private val thread = ThreadDef(ThreadId("old"), "A", ThreadKind.ARCHIVE, "A", AppId("chat"))
    private val entry = SeedEntry(OLD_ROW, thread.id, StoryInstant(date, StoryClock(FIRST)), sender.id, "Old")
    private val visible = AssetId("public")
    private val register = AssetId("register")
    private val hidden = AssetId("secret")
    private val gate = FileVisibility.Granted(PinId("later"), header.season)
    private val paper = FileContent.Document("notes", FileOrigin(header.season, ONE), TWO)
    private val text = "Only the address belongs in the save"
    private val line = Target.Line(visible, TWO)

    private fun catalog(archive: FileVisibility): TitlePack {
        val details = FileDetails("box", "Notes", date)
        val rows =
            listOf(
                FileDef(visible, details, paper, FileVisibility.Always),
                FileDef(hidden, details, paper, gate),
                FileDef(register, details, FileContent.Log("desk", paper.origin), FileVisibility.Always),
                FileDef(AssetId("old"), details, FileContent.OldChat(thread.id), archive),
            )
        return TitlePack(
            manifest,
            Cast(listOf(me, sender), listOf(thread)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            seeds = SeedHistory(listOf(entry)),
            files = FileDirectory(listOf(FileFolder("box", "Box")), rows),
        )
    }

    private fun playing(archive: FileVisibility = FileVisibility.Always): VirtualDirector<TitleSession, SessionState> {
        val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("A")))
        val pages =
            buildJsonObject {
                putJsonArray("pages") {
                    add(JsonPrimitive("First"))
                    add(JsonPrimitive(text))
                }
            }
        val rows = List(TWO) { "{\"time\":\"12:00\",\"text\":\"Entry $it\"}" }
        val table = Json.parseToJsonElement("{\"rows\":$rows}").jsonObject
        val pack =
            EpisodePack(
                header,
                listOf(Op.Ask(FIRST), Op.Lock("End", true)),
                listOf(question),
                direction = mapOf("doc.notes" to pages, "log.desk" to table),
            )
        return VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, catalog(archive), pack, clock, dispatcher = worker)
            },
            { it.state },
        ).also {
            it.director.intent(Intent.SetPace(Pace.INSTANT))
            it.director.intent(Intent.Unlock())
            it.director.intent(Intent.Focus(OpContext.InApp(files.id)))
            it.advanceUntilIdle()
        }
    }

    @Test
    fun onlyVisibleLinesCanBeSavedAndOldAddressesCannotRemoveANewerBookmark() {
        playing().use { run ->
            val session = run.director
            val job =
                run.scope.launch {
                    val before = session.state.value
                    assertFalse(session.setLinePin(before, line.copy(file = hidden), true))
                    assertFalse(session.setLinePin(before, line.copy(number = FIRST), true))
                    assertFalse(session.setLinePin(before, line.copy(number = TWO.inc()), true))
                    assertTrue(session.setLinePin(before, line, true))
                    val now = session.state.value
                    assertTrue(session.savedLines(before).isEmpty())
                    assertFalse(session.setLinePin(before, line, false))
                    assertFalse(session.setLinePin(now, line, true))
                    val saved = session.savedLines(now).single()
                    assertEquals(line, saved.line)
                    assertEquals(text, saved.excerpt)
                    val moved = now.viewState.copy(route = "app/reader/detail")
                    assertEquals(now.viewState.player, moved.player)
                    assertFalse(moved == now.viewState)
                    assertEquals(now.viewState, moved.copy(route = now.viewState.route))
                    val encoded = Json.encodeToString(now.viewState)
                    assertFalse(text in encoded)
                    assertEquals(now.viewState, Json.decodeFromString<ViewState>(encoded))
                    assertTrue(session.setLinePin(now, line, false))
                    assertTrue(session.savedLines(session.state.value).isEmpty())
                }
            run.advanceUntilIdle()
            assertTrue(job.isCompleted && !job.isCancelled)
            assertTrue(session.journal.inputs.isEmpty())
        }
    }

    @Test
    fun aRowOfARegisterIsKeptByTheSameRuleAsALine() {
        playing().use { run ->
            val session = run.director
            val row = LogRowTarget(register, TWO)
            val job =
                run.scope.launch {
                    val before = session.state.value
                    for (wrong in listOf(
                        row.copy(file = visible),
                        row.copy(number = FIRST),
                        row.copy(number = TWO.inc()),
                    )) {
                        assertFalse(session.setRowPin(before, wrong, true))
                    }
                    assertFalse(session.setLinePin(before, Target.Line(register, TWO), true))
                    assertFalse(session.setRowPin(before, row, false))
                    assertTrue(session.setRowPin(before, row, true))
                    val now = session.state.value
                    assertEquals(
                        listOf(row),
                        now.viewState.player.rowPins
                            .toList(),
                    )
                    assertFalse(session.setRowPin(before, row, false))
                    assertFalse(session.setRowPin(now, row, true))
                    assertTrue(session.setRowPin(now, row, false))
                }
            run.advanceUntilIdle()
            assertTrue(job.isCompleted && !job.isCancelled)
            assertEquals(ViewState.Player(), session.state.value.viewState.player)
            assertTrue(session.journal.inputs.isEmpty())
        }
    }

    @Test
    fun severalRowsAreOneActAndOneFrame() {
        playing().use { run ->
            val session = run.director
            val both = persistentListOf(LogRowTarget(register, ONE), LogRowTarget(register, TWO))
            val job =
                run.scope.launch {
                    val before = session.state.value
                    assertFalse(session.setRowPins(before, both.adding(LogRowTarget(register, TWO.inc())), true))
                    assertTrue(before === session.state.value)
                    assertTrue(session.setRowPins(before, both, true))
                    val now = session.state.value
                    assertEquals(before.viewState.copy(player = ViewState.Player(rowPins = both)), now.viewState)
                    assertFalse(session.setRowPins(before, both, false))
                    assertTrue(session.setRowPins(now, both, false))
                }
            run.advanceUntilIdle()
            assertTrue(job.isCompleted && !job.isCancelled)
            assertEquals(ViewState.Player(), session.state.value.viewState.player)
            assertTrue(session.journal.inputs.isEmpty())
        }
    }

    @Test
    fun refocusingTheSameAppPreservesThePublishedFrameButAnEqualCopyCannotWrite() {
        playing().use { run ->
            val session = run.director
            val before = session.state.value
            session.intent(Intent.Focus(OpContext.InApp(files.id)))
            run.advanceUntilIdle()
            assertTrue(before === session.state.value)
            val job =
                run.scope.launch {
                    val pins = persistentListOf(ViewState.PagePin(header.season.value, ONE, ONE))
                    assertFalse(session.savePagePins(before.copy(), pins))
                    assertFalse(session.setLinePin(before.copy(), line, true))
                    assertTrue(session.savePagePins(before, pins))
                    assertEquals(pins, session.state.value.viewState.player.pagePins)
                    assertFalse(session.savePagePins(before, persistentListOf()))
                    assertTrue(session.setLinePin(session.state.value, line, true))
                }
            run.advanceUntilIdle()
            assertTrue(job.isCompleted && !job.isCancelled)
        }
    }

    @Test
    fun theOldShapeRoundTripsWithoutSerializingEmptyPlayerData() {
        val encoded = """{"route":"files","searches":["desk"]}"""
        val restored = Json.decodeFromString<ViewState>(encoded)
        val (_, _, _, route, recent) = restored
        assertEquals("files", route)
        assertEquals("desk", recent.single())
        assertEquals(ViewState.Player(), restored.player)
        assertEquals(encoded, Json.encodeToString(restored))
        assertEquals(restored.hashCode(), restored.copy().hashCode())
    }

    @Test
    fun hiddenArchiveOrUnfocusedBrowserCannotSaveASeed() {
        val save = Input.SavePin(thread.id, entry.seq.toInt())
        playing(gate).use { run ->
            val owner = run.director
            owner.playFrom(owner.state.value, save) { ok, _ -> assertFalse(ok) }
            run.advanceUntilIdle()
            assertTrue(owner.journal.inputs.isEmpty())
        }
        playing().use { run ->
            val owner = run.director
            val live = owner.state.value
            owner.playFrom(live, save.copy(seq = FIRST)) { ok, _ -> assertFalse(ok) }
            owner.playFrom(live, save.copy(seq = save.seq.dec())) { ok, _ -> assertFalse(ok) }
            owner.intent(Intent.Focus(null))
            run.advanceUntilIdle()
            owner.playFrom(owner.state.value, save) { ok, _ -> assertFalse(ok) }
            run.advanceUntilIdle()
            assertTrue(owner.journal.inputs.isEmpty())
            owner.intent(Intent.Focus(OpContext.InApp(files.id)))
            run.advanceUntilIdle()
            owner.playFrom(owner.state.value, save) { ok, _ -> assertTrue(ok) }
            run.advanceUntilIdle()
            assertEquals(save, owner.journal.inputs.single())
            assertNull(owner.state.value.lastRejection)
        }
    }

    private companion object {
        const val OLD_ROW = -1L
        const val YEAR = 2024
        const val FIRST = 0
        const val ONE = 1
        const val TWO = 2
    }
}
