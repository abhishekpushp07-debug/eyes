package studio.engine.night

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.putJsonArray
import studio.engine.director.Pace
import studio.engine.query.TIMELINE
import studio.engine.query.Timelines
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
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
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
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
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import studio.script.model.story.Way
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * One evening: a neighbour writes, a guard's book is copied, and only later somebody says that its clock runs fast.
 * The last question asks when the guard was out of everybody's sight.
 */
internal class Night(
    val pack: EpisodePack = nightPack(),
    cast: Cast = nightCast,
    title: TitlePack = nightTitle(cast),
) : AutoCloseable {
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
    val frame get() = session.state.value

    init {
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        for (chat in listOf(NEIGHBOUR, HIDDEN, NEIGHBOUR)) focus(OpContext.InThread(chat))
    }

    fun focus(context: OpContext) {
        session.intent(Intent.Focus(context))
        run.advanceUntilIdle()
    }

    fun board() = timelines.board(session, session.state.value)

    /** What the list of last resort is made of. */
    fun reach() =
        timelines
            .board(session, frame, all = true)
            .entries
            .filter { it.source is Target.Message }
            .map { it.text }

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

    /** The voice note is the last thing he gets, and it has no words of its own. */
    fun keepVoice() {
        val rows =
            session.state.value.view
                .items(OpContext.InThread(NEIGHBOUR))
        play(Input.SavePin(NEIGHBOUR, rows.last { (it as? Item.Bubble)?.body is Body.Media }.seq))
    }

    fun keepLine() = inFiles { session.setLinePin(frame, GATE, true) }

    fun keepRow(
        saved: Boolean = true,
        row: LogRowTarget = RING,
    ) = inFiles { session.setRowPin(frame, row, saved) }

    private fun inFiles(act: suspend () -> Boolean) {
        focus(OpContext.InApp(FILES.id))
        val job = run.scope.launch { assertTrue(act()) }
        run.advanceUntilIdle()
        assertTrue(job.isCompleted && !job.isCancelled)
    }

    fun goOn() {
        session.playFrom(session.state.value, Input.Choose(FIRST, FIRST)) { taken, _ -> assertTrue(taken) }
        run.advanceUntilIdle()
    }

    /** Hands [target] in from the line, and says what became of it. */
    fun answer(
        target: Target,
        question: Int = ONE,
    ): String {
        var result = REFUSED
        val input = Input.Submit(question, target)
        val taken = timelines.answer(session, frame, input, { result = MISSED }, { result = SENT })
        assertEquals(taken, result != REFUSED)
        return result
    }

    fun play(input: Input) {
        session.intent(Intent.Play(input))
        run.advanceUntilIdle()
    }

    override fun close() = run.close()
}

internal const val BOOK = "book"
internal const val SEEN = "I saw him at ten past nine"
private const val TOLD = "That clock runs fast, seven minutes"
internal const val REFUSED = "refused"
internal const val MISSED = "missed"
internal const val SENT = "sent"
internal const val FIRST = 0
internal const val ONE = 1
private const val FAST = 7

/** Longer than the nineteen minutes between the two times that were written down. */
private const val ROAD = 25
private val DATE = checkNotNull(StoryDate.parse("1 Jan 2030").getOrNull())
internal val NEIGHBOUR = ThreadId("neighbour")
internal val HIDDEN = ThreadId("hidden")
internal val CLUE = PinId("P1")
private val PAPER = AssetId("book")
private val CALLS = AssetId("calls")
internal val GATE = Target.Line(PAPER, ONE)

/** The second row of what the operator wrote down. */
internal val RING = LogRowTarget(CALLS, ONE.inc())
private val FILES = AppDef(AppId("files"), "files", "Files")
private val CHAT = AppId("chat")
private val SEASON = SeasonId("s")
private val neighbour = Contact(ContactId("neighbour"), "Neighbour")
private val guard = Contact(ContactId("guard"), "Guard")
private val me = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
private val season = SeasonDef(SEASON, "S", listOf(EpisodeRef(EpisodeId("e1"), ONE, "e1.story")))
private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = listOf(season), apps = listOf(FILES))
private val gate = TimelineTable.Lane(LaneId("guard"), contact = guard.id)
private val desk = TimelineTable.Lane(LaneId("desk"), name = "Desk phone")

internal val nightTable =
    TimelineTable(
        lanes = listOf(gate, desk),
        facts =
            listOf(
                TimelineTable.Fact(GATE, gate.id, at("21:29"), place = PlaceId("gate"), clock = BOOK),
                TimelineTable.Fact(Target.Pin(CLUE), gate.id, at("21:29")),
                TimelineTable.Fact(
                    Target.Message(NEIGHBOUR, SEEN),
                    gate.id,
                    at("21:10"),
                    place = PlaceId("yard"),
                ),
                TimelineTable.Fact(RING, desk.id, at("21:15")),
            ),
        clocks = listOf(TimelineTable.Clock(BOOK, "Guard's book", -FAST, Target.Message(NEIGHBOUR, TOLD))),
        ways = listOf(Way(PlaceId("yard"), PlaceId("gate"), ROAD)),
        shortest = FAST.inc(),
    )

/** Twelve minutes with the book's clock put right, nineteen without. The second answer names a thing nobody has. */
internal val whenWasHeAway =
    listOf(
        OptionDef("Twelve minutes", targets = listOf(SpanTarget(at("21:10"), at("21:22"), gate.id.value))),
        OptionDef("Those two", targets = listOf(SetOf(setOf(GATE, Target.Message(NEIGHBOUR, "I saw him"))))),
        OptionDef("Nothing yet", targets = listOf(SetOf(setOf(GATE, Target.Pin(PinId("P2")))))),
    )

private val pages = FileContent.Document("book", FileOrigin(SEASON, ONE), ONE)
private val calls = FileContent.Log("calls", FileOrigin(SEASON, ONE))
internal val nightCast =
    Cast(
        listOf(me, neighbour, guard),
        listOf(
            ThreadDef(NEIGHBOUR, "Neighbour", ThreadKind.CHAT, "N", CHAT, listOf(me.id, neighbour.id)),
            ThreadDef(HIDDEN, "+00 000", ThreadKind.UNKNOWN_NUMBER, "?", CHAT, listOf(me.id, guard.id)),
        ),
    )

internal fun nightTitle(cast: Cast = nightCast) =
    TitlePack(
        manifest,
        cast,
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
                    FileDef(CALLS, FileDetails("box", "Desk phone", DATE), calls, FileVisibility.Always),
                ),
            ),
    )

internal fun nightPack(
    table: TimelineTable? = nightTable,
    options: List<OptionDef> = whenWasHeAway,
): EpisodePack {
    val page: JsonObject = buildJsonObject { putJsonArray("pages") { add(JsonPrimitive("Out by the gate")) } }
    val rows = listOf("20:40" to "Out", "21:15" to "In").map { "{\"time\":\"${it.first}\",\"text\":\"${it.second}\"}" }
    val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("Go on")))
    val asked =
        InteractionDef(Presentation.TOOL, TIMELINE, Resolution.COMMIT, "When did nobody see him?", null, options)
    return EpisodePack(
        PackHeader(manifest.id, SEASON, ONE, "", DATE, ""),
        listOf(
            Op.Enter(OpContext.InThread(HIDDEN)),
            Op.Say(guard.id, Body.Text("Stop"), at("20:50")),
            Op.Enter(OpContext.InThread(NEIGHBOUR)),
            Op.Say(neighbour.id, Body.Text("home"), at("21:00")),
            Op.Ask(FIRST),
            Op.Say(neighbour.id, Body.Text(TOLD), at("22:00")),
            Op.Say(neighbour.id, Body.Text(SEEN), at("22:05")),
            Op.Say(neighbour.id, Body.Text("Who says that? $SEEN, and nothing more"), at("22:05")),
            Op.Say(neighbour.id, Body.Media("voice", seconds = FAST, transcript = "He had blood on him"), at("22:06")),
            Op.Grant(CLUE),
            Op.Ask(ONE),
            Op.Lock("End", true),
        ),
        listOf(question, asked),
        pins = listOf(PinDef(CLUE, "Ticket", "A torn ticket")),
        places = mapOf(PlaceId("gate") to "East gate", PlaceId("yard") to "Yard"),
        direction = mapOf("doc.book" to page, "log.calls" to Json.parseToJsonElement("{\"rows\":$rows}").jsonObject),
    ).withTables(
        emptyMap(),
        listOfNotNull(table).associate { TimelineTable.TABLE.name to TimelineTable.TABLE.encode(it) },
    )
}

private fun at(time: String) = StoryInstant(DATE, checkNotNull(StoryClock.parse(time).getOrNull()))
