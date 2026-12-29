package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray
import studio.engine.director.Pace
import studio.engine.query.Timelines
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.PlaceId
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
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One evening: a neighbour writes, a guard's book is copied, and only later somebody says that its clock runs fast. */
internal class TimelinesTest {
    @Test
    fun aThingIsOnTheLineOnlyWhenItIsKept() =
        evening { night ->
            assertEquals("", night.lines())
            night.keep("home")
            assertEquals("neighbour 21:00 home", night.lines())
            night.keepLine()
            assertEquals("guard 21:29 Out by the gate | neighbour 21:00 home", night.lines())
            night.play(Input.DropPin(NEIGHBOUR, night.seq("home")))
            assertEquals("guard 21:29 Out by the gate", night.lines())
        }

    @Test
    fun aClueStandsWhereTheWriterPutsItAndCarriesItsWords() =
        evening { night ->
            night.goOn()
            assertEquals("guard 21:29 A torn ticket", night.lines())
            val (entry) = night.board().entries
            assertEquals("Ticket" to Target.Pin(CLUE), entry.from to entry.source)
        }

    @Test
    fun aClockIsKnownWithTheSentenceThatTellsItAndNotOneItemEarlier() =
        evening { night ->
            night.keepLine()
            assertTrue(night.board().clocks.isEmpty())
            night.goOn()
            val board = night.board()
            assertEquals("Guard's book", board.clocks.single().name)
            val before = board.facts()
            val after = board.facts(setOf(board.clocks.single().id))
            assertEquals("21:29 21:22", "${before.first().at.clock} ${after.first().at.clock}")
            assertEquals(before.map { it.shown }, after.map { it.shown })
        }

    /** The writer's word replaces what a message says by itself: it speaks of another person at another time. */
    @Test
    fun aStatementAboutSomebodyElseStandsOnThatPersonsThread() =
        evening { night ->
            night.goOn()
            night.keep("I saw him")
            assertEquals("guard 21:10 I saw him at ten past nine | guard 21:29 A torn ticket", night.lines())
        }

    /** Row four of the finished paper is row four for everybody, whatever he found first. */
    @Test
    fun theOrderOfKeepingLeavesNoTrace() {
        val words = listOf("home", "I saw him", "runs fast")
        val (first, last) = listOf(words, words.reversed()).map(::keptInOrder)
        assertEquals(first, last)
        assertEquals(words.size.inc(), first.size)
    }

    /** The contact behind a number is known to the pack and not to the player. */
    @Test
    fun aNumberWithoutANameKeepsItsOwnThread() =
        evening { night ->
            night.play(Input.SavePin(HIDDEN, night.seq("Stop", HIDDEN)))
            val lane = night.board().lanes.single()
            assertEquals(LaneId(HIDDEN.value), lane.id)
            assertNull(lane.contact)
            assertTrue("guard" !in "${lane.name} ${night.board().entries.single().from}")
        }

    @Test
    fun anOldFrameAndATitleWithoutATableGiveNothing() =
        evening { night ->
            val old = night.session.state.value
            night.keep("home")
            assertTrue(
                night.timelines
                    .board(night.session, old)
                    .entries
                    .isEmpty(),
            )
            assertNull(Timelines.of(pack(table = null)))
        }

    private fun keptInOrder(words: List<String>): List<String> =
        evening { night ->
            night.goOn()
            words.forEach(night::keep)
            night.board().entries.map { it.text }
        }

    private fun <T> evening(test: (Night) -> T): T = Night().use(test)

    private class Night : AutoCloseable {
        private val pack = pack(table)
        val timelines = checkNotNull(Timelines.of(pack))
        private val run: VirtualDirector<TitleSession, SessionState> =
            VirtualDirector(
                { scope, clock ->
                    val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, pack, clock, dispatcher = worker)
                },
                { it.state },
            )
        val session get() = run.director

        init {
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            focus(OpContext.InThread(NEIGHBOUR))
            focus(OpContext.InThread(HIDDEN))
            focus(OpContext.InThread(NEIGHBOUR))
        }

        private fun focus(context: OpContext) {
            session.intent(Intent.Focus(context))
            run.advanceUntilIdle()
        }

        fun board() = timelines.board(session, session.state.value)

        fun lines(): String {
            val board = board()
            val rows =
                board.entries.zip(
                    board.facts(),
                ) { entry, fact -> "${fact.lane} ${fact.shown.clock} ${entry.text}" }
            return rows.sorted().joinToString(" | ")
        }

        fun seq(
            words: String,
            thread: ThreadId = NEIGHBOUR,
        ): Int {
            val rows =
                session.state.value.view
                    .items(OpContext.InThread(thread))
            return rows.first { words in ((it as? Item.Bubble)?.body as? Body.Text)?.text.orEmpty() }.seq
        }

        fun keep(words: String) = play(Input.SavePin(NEIGHBOUR, seq(words)))

        fun keepLine() {
            focus(OpContext.InApp(FILES.id))
            val job = run.scope.launch { assertTrue(session.setLinePin(session.state.value, GATE, true)) }
            run.advanceUntilIdle()
            assertTrue(job.isCompleted && !job.isCancelled)
        }

        fun goOn() {
            session.playFrom(session.state.value, Input.Choose(FIRST, FIRST)) { taken, _ -> assertTrue(taken) }
            run.advanceUntilIdle()
        }

        fun play(input: Input) {
            session.intent(Intent.Play(input))
            run.advanceUntilIdle()
        }

        override fun close() = run.close()
    }
}

private const val FIRST = 0
private const val ONE = 1
private const val FAST = 7
private val DATE = checkNotNull(StoryDate.parse("1 Jan 2030").getOrNull())
private val NEIGHBOUR = ThreadId("neighbour")
private val HIDDEN = ThreadId("hidden")
private val CLUE = PinId("P1")
private val PAPER = AssetId("book")
private val GATE = Target.Line(PAPER, ONE)
private val FILES = AppDef(AppId("files"), "files", "Files")
private val CHAT = AppId("chat")
private val SEASON = SeasonId("s")
private val neighbour = Contact(ContactId("neighbour"), "Neighbour")
private val guard = Contact(ContactId("guard"), "Guard")
private val me = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(FILES))
private val gate = TimelineTable.Lane(LaneId("guard"), contact = guard.id)

private val table =
    TimelineTable(
        lanes = listOf(gate),
        facts =
            listOf(
                TimelineTable.Fact(GATE, gate.id, at("21:29"), place = PlaceId("gate"), clock = "book"),
                TimelineTable.Fact(Target.Pin(CLUE), gate.id, at("21:29")),
                TimelineTable.Fact(Target.Message(NEIGHBOUR, "I saw him"), gate.id, at("21:10")),
            ),
        clocks = listOf(TimelineTable.Clock("book", "Guard's book", -FAST, Target.Message(NEIGHBOUR, "runs fast"))),
    )

private val pages = FileContent.Document("book", FileOrigin(SEASON, ONE), ONE)
private val title =
    TitlePack(
        manifest,
        Cast(
            listOf(me, neighbour, guard),
            listOf(
                ThreadDef(NEIGHBOUR, "Neighbour", ThreadKind.CHAT, "N", CHAT, listOf(me.id, neighbour.id)),
                ThreadDef(HIDDEN, "+00 000", ThreadKind.UNKNOWN_NUMBER, "?", CHAT, listOf(me.id, guard.id)),
            ),
        ),
        emptyMap(),
        CatalogEntry.from(manifest),
        emptyMap(),
        emptyMap(),
        false,
        files =
            FileDirectory(
                listOf(FileFolder("box", "Box")),
                listOf(
                    FileDef(PAPER, FileDetails("box", "Guard's book", DATE), pages, FileVisibility.Always),
                ),
            ),
    )

private fun pack(table: TimelineTable?): EpisodePack {
    val page: JsonObject = buildJsonObject { putJsonArray("pages") { add(JsonPrimitive("Out by the gate")) } }
    val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("Go on")))
    return EpisodePack(
        PackHeader(manifest.id, SEASON, ONE, "", DATE, ""),
        listOf(
            Op.Enter(OpContext.InThread(HIDDEN)),
            Op.Say(guard.id, Body.Text("Stop"), at("20:50")),
            Op.Enter(OpContext.InThread(NEIGHBOUR)),
            Op.Say(neighbour.id, Body.Text("home"), at("21:00")),
            Op.Ask(FIRST),
            Op.Say(neighbour.id, Body.Text("That clock runs fast, seven minutes"), at("22:00")),
            Op.Say(neighbour.id, Body.Text("I saw him at ten past nine"), at("22:05")),
            Op.Grant(CLUE),
            Op.Ask(ONE),
            Op.Lock("End", true),
        ),
        listOf(question, question),
        pins = listOf(PinDef(CLUE, "Ticket", "A torn ticket")),
        direction = mapOf("doc.book" to page) + listOfNotNull(table?.let { TimelineTable.NAME to it.toJson() }),
    )
}

private fun at(time: String) = StoryInstant(DATE, checkNotNull(StoryClock.parse(time).getOrNull()))
