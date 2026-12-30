package studio.engine.night

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.query.TIMELINE
import studio.engine.query.Timelines
import studio.engine.query.confirmSearchOption
import studio.engine.query.localToolOptions
import studio.engine.query.searchOptions
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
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
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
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
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An old chat lies in the phone from the first minute, and he may not have the file that opens it yet. */
internal class HiddenChatTest {
    /** Neither the list of last resort nor a clock says a word of a chat that he cannot open. */
    @Test
    fun nothingTellsOfAChatHeDoesNotHave() {
        val later = FileVisibility.Granted(PinId("later"), HEADER.season)
        for (kind in listOf(ThreadKind.ARCHIVE, ThreadKind.CHAT)) assertEquals(NOTHING, told(kind, later), "$kind")
        assertEquals(NOTHING, told(ThreadKind.ARCHIVE, null))
    }

    @Test
    fun aChatHeCanOpenIsOnTheListAndTellsOfTheClock() {
        val all = listOf("The two", "The silence") to listOf(GATE)
        for (kind in listOf(ThreadKind.ARCHIVE, ThreadKind.CHAT)) {
            assertEquals(all, told(kind, FileVisibility.Always), "$kind")
        }
        assertEquals(all, told(ThreadKind.CHAT, null))
    }

    /** The list of a search holds the paper that lies open, and the old chat only for whoever can open that too. */
    @Test
    fun theListOfASearchKeepsTheChatToItself() {
        val asked =
            listOf(OptionDef("The words", targets = listOf(SECRET)), OptionDef("The gate", targets = listOf(LINE)))
        val search = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "?", null, asked)
        val later = FileVisibility.Granted(PinId("later"), HEADER.season)

        fun listed(
            kind: ThreadKind,
            gate: FileVisibility?,
        ): List<String> =
            open(title(kind, gate), packed(search)).use { run ->
                val session = run.director
                val rows = session.searchOptions(session.state.value, MISSES)
                assertTrue(session.confirmSearchOption(session.state.value, rows.last(), MISSES) { assertTrue(it) })
                run.advanceUntilIdle()
                assertEquals(Input.Choose(FIRST, ONE), session.journal.inputs.single())
                rows.map { it.label }
            }
        for (kind in listOf(ThreadKind.ARCHIVE, ThreadKind.CHAT)) {
            assertEquals(listOf("The gate"), listed(kind, later), "$kind")
            assertEquals(listOf("The words", "The gate"), listed(kind, FileVisibility.Always), "$kind")
        }
        assertEquals(listOf("The gate"), listed(ThreadKind.ARCHIVE, null))
        assertEquals(listOf("The words", "The gate"), listed(ThreadKind.CHAT, null))
    }

    /** The options of the list, and the clocks he knows of. */
    private fun told(
        kind: ThreadKind,
        gate: FileVisibility?,
    ): Pair<List<String>, List<String>> =
        open(title(kind, gate)).use { run ->
            val session = run.director
            val frame = session.state.value
            val board = checkNotNull(Timelines.of(PACK)).board(session, frame)
            session.localToolOptions(frame, MISSES, NO_TIME).map { it.label } to board.clocks.map { it.id }
        }

    private fun open(
        title: TitlePack,
        pack: EpisodePack = PACK,
    ): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = worker)
            },
            { it.state },
        ).also { run ->
            val first = listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InThread(NOW)))
            first.forEach(run.director::intent)
            run.advanceUntilIdle()
        }

    private fun title(
        kind: ThreadKind,
        gate: FileVisibility?,
    ): TitlePack {
        val both = listOf(ME.id, GUARD.id)
        val threads =
            listOf(
                ThreadDef(OLD, "Old", kind, "Old", CHAT, both, true),
                ThreadDef(NOW, "Now", ThreadKind.CHAT, "Now", CHAT, both),
            )
        val notes = FileContent.Document("notes", FileOrigin(HEADER.season, ONE), ONE)
        val old = gate?.let { FileDef(AssetId("old"), DETAILS, FileContent.OldChat(OLD), it) }
        val files = listOfNotNull(FileDef(LINE.file, DETAILS, notes, FileVisibility.Always), old)
        return TitlePack(
            MANIFEST,
            Cast(listOf(ME, GUARD), threads),
            emptyMap(),
            CatalogEntry.from(MANIFEST),
            emptyMap(),
            emptyMap(),
            false,
            seeds = SeedHistory(listOf(SeedEntry(BEFORE, OLD, at("21:00"), GUARD.id, SECRET.fragment))),
            files = FileDirectory(listOf(FileFolder("box", "Box")), files),
        )
    }

    private companion object {
        const val GATE = "gate"
        const val FAST = -7
        const val BEFORE = -1L
        const val MISSES = 3
        const val NO_TIME = 0L
        val NOTHING = emptyList<String>() to emptyList<String>()
        val DATE = checkNotNull(StoryDate.parse("1 Jan 2030").getOrNull())
        val OLD = ThreadId("old")
        val NOW = ThreadId("now")
        val CHAT = AppId("chat")
        val SECRET = Target.Message(OLD, "I buried it at nine")
        val LINE = Target.Line(AssetId("paper"), ONE)
        val DETAILS = FileDetails("box", "Notes", DATE)
        val ME = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
        val GUARD = Contact(ContactId("guard"), "Guard")
        val APPS = listOf(AppDef(AppId("files"), "files", "Files"))
        val MANIFEST = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = APPS)
        val HEADER = PackHeader(MANIFEST.id, SeasonId("s"), ONE, "", DATE, "")
        val TABLE =
            LaneId("guard").let { lane ->
                TimelineTable(
                    listOf(TimelineTable.Lane(lane, contact = GUARD.id)),
                    listOf(
                        TimelineTable.Fact(SECRET, lane, at("21:00")),
                        TimelineTable.Fact(LINE, lane, at("21:40"), clock = GATE),
                    ),
                    listOf(TimelineTable.Clock(GATE, "Gate", FAST, SECRET)),
                )
            }
        val OPTIONS =
            listOf(
                OptionDef("The two", targets = listOf(SetOf(setOf(SECRET, LINE)))),
                OptionDef("The silence", targets = listOf(SpanTarget(at("21:00"), at("21:33"), "guard"))),
            )
        val PACK = packed(InteractionDef(Presentation.TOOL, TIMELINE, Resolution.COMMIT, "?", null, OPTIONS))

        fun packed(question: InteractionDef) =
            EpisodePack(
                HEADER,
                listOf(
                    Op.Enter(OpContext.InThread(NOW)),
                    Op.Say(GUARD.id, Body.Text("Hello"), at("22:00")),
                    Op.Ask(FIRST),
                    Op.Lock("End", true),
                ),
                listOf(question),
                direction =
                    mapOf(
                        "doc.notes" to buildJsonObject { putJsonArray("pages") { add(JsonPrimitive("By the gate")) } },
                        TimelineTable.TABLE.name to TimelineTable.TABLE.encode(TABLE),
                    ),
            )

        fun at(time: String) = StoryInstant(DATE, checkNotNull(StoryClock.parse(time).getOrNull()))
    }
}
