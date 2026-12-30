package studio.surfaces.timeline

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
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
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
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

/**
 * Two evenings, told in one chat. On the later one somebody was seen at ten past nine and written into a book at half
 * past, and the book runs seven minutes fast. He is asked when nobody saw her, and with more [questions] he is asked again.
 */
internal class LineStory(
    questions: Int = ONE,
) : AutoCloseable {
    val pack = linePack(questions)
    private val run: VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = worker)
            },
            { it.state },
        )
    val session: TitleSession get() = run.director
    val frame: SessionState get() = session.state.value

    init {
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(CHAT))
        settle()
    }

    fun board(): Timelines.Board = checkNotNull(Timelines.of(pack)).board(session, frame)

    fun keep(vararg words: String) {
        for (word in words) tell(Intent.Play(Input.SavePin(KIT, seq(word))))
    }

    fun drop(word: String) = tell(Intent.Play(Input.DropPin(KIT, seq(word))))

    private fun seq(word: String): Int =
        frame.view
            .items(CHAT)
            .first { word in ((it as? Item.Bubble)?.body as? Body.Text)?.text.orEmpty() }
            .seq

    fun tell(intent: Intent) {
        session.intent(intent)
        settle()
    }

    /** Something changes on his phone that has nothing to do with the line. */
    fun publish() {
        val before = frame
        tell(Intent.SetPace(if (before.director.pace == Pace.FAST) Pace.INSTANT else Pace.FAST))
        check(frame !== before)
    }

    /** He starts the episode again and comes to the same question. */
    fun begin() {
        val before = frame.playback
        for (step in listOf(
            Intent.StartEpisode(ONE),
            Intent.SetPace(Pace.INSTANT),
            Intent.Unlock(),
            Intent.Focus(CHAT),
        )) {
            tell(step)
        }
        check(frame.playback != before)
    }

    /** The question is answered somewhere else. */
    fun moveOn() {
        val asked = checkNotNull(frame.interaction).index
        tell(Intent.Play(Input.Submit(asked, right)))
        check(frame.interaction?.index != asked)
    }

    /** Keeps the call that nobody took. */
    fun keepCall() = keep(CALL)

    /** Keeps the line of the gate book: a car came in, by the clock that runs fast. */
    fun keepRow() = keep(CAR)

    private fun keep(row: LogRowTarget) {
        session.intent(Intent.Focus(OpContext.InApp(FILES.id)))
        settle()
        val job = run.scope.launch { check(session.setRowPin(frame, row, true)) }
        settle()
        check(job.isCompleted && !job.isCancelled)
    }

    fun settle() = run.advanceUntilIdle()

    override fun close() = run.close()

    companion object {
        const val YARD = "Lamp out in the yard"
        const val DARK = "Dark there by twenty to ten"
        const val SEEN = "I saw her at ten past nine"
        const val BOOK = "The book says half past nine"
        const val RANG = "The desk phone rang at quarter past"
        const val TOLD = "That book runs seven minutes fast"
        val right = SpanTarget(at("21:10"), at("21:22"), "mina")
        val pair = SetOf(setOf(message(SEEN), message(BOOK)))
    }
}

private val SEASON = SeasonId("s")
private val CALLS = AssetId("calls")
private val CALL = LogRowTarget(CALLS, ONE)
private val GATE_BOOK = AssetId("gate-book")
private val CAR = LogRowTarget(GATE_BOOK, ONE)
private val FILES = AppDef(AppId("files"), "files", "Files")
private const val ONE = 1
private const val FAST = 7
private const val ROAD = 25
private val KIT = ThreadId("kit")
private val CHAT = OpContext.InThread(KIT)
private val today = checkNotNull(StoryDate.parse("14 Mar 2028").getOrNull())
private val before = checkNotNull(StoryDate.parse("28 Feb 2028").getOrNull())
private val kit = Contact(ContactId("kit"), "Kit")
private val mina = Contact(ContactId("mina"), "Mina")
private val me = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(FILES))
private val yard = PlaceId("yard")
private val gate = PlaceId("gate")

private fun at(
    time: String,
    date: StoryDate = today,
) = StoryInstant(date, checkNotNull(StoryClock.parse(time).getOrNull()))

private fun message(words: String) = Target.Message(KIT, words)

private val table =
    TimelineTable(
        lanes = listOf(TimelineTable.Lane(LaneId("mina"), mina.id), TimelineTable.Lane(LaneId("desk"), name = "Desk")),
        facts =
            listOf(
                TimelineTable.Fact(message(LineStory.YARD), LaneId("mina"), at("21:00", before), place = yard),
                TimelineTable.Fact(message(LineStory.DARK), LaneId("mina"), at("21:40", before), place = yard),
                TimelineTable.Fact(message(LineStory.SEEN), LaneId("mina"), at("21:10"), place = yard),
                TimelineTable.Fact(message(LineStory.BOOK), LaneId("mina"), at("21:29"), place = gate, clock = "book"),
                TimelineTable.Fact(message(LineStory.RANG), LaneId("desk"), at("21:15")),
                TimelineTable.Fact(CALL, LaneId("desk"), at("21:26")),
                TimelineTable.Fact(CAR, LaneId("desk"), at("21:32"), clock = "book"),
            ),
        clocks = listOf(TimelineTable.Clock("book", "Gate book", -FAST, message(LineStory.TOLD))),
        ways = listOf(Way(yard, gate, ROAD)),
    )

private val title =
    TitlePack(
        manifest,
        Cast(
            listOf(me, kit, mina),
            listOf(ThreadDef(KIT, "kit", ThreadKind.CHAT, "Chat with Kit", AppId("chat"), listOf(me.id, kit.id))),
        ),
        emptyMap(),
        CatalogEntry.from(manifest),
        emptyMap(),
        emptyMap(),
        false,
        files =
            FileDirectory(
                listOf(FileFolder("box", "Box")),
                listOf(log(CALLS, "Desk phone"), log(GATE_BOOK, "Gate book")),
            ),
    )

private fun log(
    id: AssetId,
    name: String,
) = FileDef(
    id,
    FileDetails("box", name, today),
    FileContent.Log(id.value, FileOrigin(SEASON, ONE)),
    FileVisibility.Always,
)

/** As the book of the writer lays it into a pack: how the call went stands there in a word of ours. */
private const val OPERATOR =
    """{"form":"calls","columns":["Number","Length"],"rows":[{"time":"21:26","text":"missed","cells":["40114","–"]}]}"""

private const val GATE = """{"rows":[{"time":"21:32","text":"Car in"}]}"""

private fun linePack(questions: Int): EpisodePack {
    val said =
        with(LineStory) { listOf(YARD, DARK, SEEN, BOOK, RANG, TOLD) }
            .map { Op.Say(kit.id, Body.Text(it), at("22:00")) }
    val options =
        listOf(
            OptionDef("Twelve minutes", targets = listOf(LineStory.right)),
            OptionDef("Those two", targets = listOf(LineStory.pair)),
        )
    val asked =
        InteractionDef(Presentation.TOOL, "timeline", Resolution.COMMIT, "When did nobody see her?", null, options)
    return EpisodePack(
        PackHeader(manifest.id, SEASON, ONE, "", today, ""),
        listOf(Op.Enter(CHAT)) + said + List(questions, Op::Ask) + Op.Lock("End", true),
        List(questions) { asked },
        places = mapOf(yard to "Yard", gate to "East gate"),
        direction =
            mapOf("log.calls" to OPERATOR, "log.gate-book" to GATE).mapValues { (_, log) ->
                Json.parseToJsonElement(log).jsonObject
            },
    ).withTables(emptyMap(), mapOf(TimelineTable.TABLE.name to TimelineTable.TABLE.encode(table)))
}
