package studio.surfaces

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Registry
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
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PastMember
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.clock.ClockAnswers
import studio.surfaces.clock.ClockQuestion
import studio.surfaces.clock.ClockRenderer
import studio.surfaces.clock.ClockRequest
import studio.surfaces.clock.ClockSource
import studio.surfaces.clock.clockSurface
import studio.surfaces.clock.registerClock
import studio.surfaces.tool.MountedTool
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

internal const val ZERO = 0
internal const val ONE = 1
internal const val TWO = 2
internal const val THREE = 3
internal const val FOUR = 4
internal const val CLOCK = "clock"
internal const val DAY = 1_440L
internal val GROUP = ThreadId("group")
internal val LOG = AssetId("log")
internal val DOCUMENT = AssetId("document")
private const val FIRST_MINUTE = 71
private const val FINAL_MINUTE = 80
internal val FROM = StoryClock(FIRST_MINUTE)
internal val TO = StoryClock(FINAL_MINUTE)

internal class ClockPolicy(
    val retry: Boolean = false,
    val binding: JsonObject? = null,
    val visibleLog: Boolean = false,
    /** The papers are always those of the first. */
    val evening: Int = ONE,
    /** The hours of the register, from the top down. */
    val hours: List<StoryClock> = listOf(FROM, TO),
)

internal class ClockFixture(
    target: Target? = null,
    reveal: Long = 0L,
    last: Long = 50L,
    tool: String = CLOCK,
    policy: ClockPolicy = ClockPolicy(),
) : AutoCloseable {
    private val player = Contact(ContactId("self"), "You", kind = ContactKind.ME)
    private val other = Contact(ContactId("sender"), "Nia")
    private val dispatcher = Contact(ContactId("dispatch"), "Dispatch")
    private val relief = Contact(ContactId("relief"), "Lin")
    private val thread = ThreadDef(GROUP, "Dispatch", ThreadKind.GROUP, "Dispatch", AppId("chat"), preexisting = true)
    val cast = Cast(listOf(player, other, dispatcher, relief), listOf(thread))
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList())
    private val date = StoryDate(YEAR, ONE, ONE)
    private val first = StoryInstant(date, FROM)
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", date, "")
    private val origin = FileOrigin(header.season, ONE)
    private val gate = FileVisibility.AtAnchor(origin, ZERO)
    private val details = FileDetails("folder", "F", date)
    private val logGate = if (policy.visibleLog) FileVisibility.Always else gate
    private val log = FileDef(LOG, details, FileContent.Log("a", origin), logGate)
    private val document = FileDef(DOCUMENT, details, FileContent.Document("b", origin, THREE), gate)
    private val directory = FileDirectory(listOf(FileFolder("folder", "F")), listOf(log, document))
    private val options =
        target?.let { listOf(OptionDef("A", targets = listOf(it))) } ?: List(THREE) {
            val outcome = if (policy.retry && it == ZERO) ChoiceResult.WRONG else ChoiceResult.RIGHT
            OptionDef(listOf("The first shift", "The second shift", "Neither shift")[it], result = outcome)
        }
    private val resolution = if (policy.retry) Resolution.RETRY else Resolution.COMMIT
    private val ask =
        InteractionDef(Presentation.TOOL, tool, resolution, "Which shift overlaps the call?", null, options)
    private val entries =
        listOf(
            PastMember("a", other.id, first + ENTRY, StoryInstant(date, TO)),
            PastMember("b", player.id, first + MID, first + LATER),
            PastMember("c", relief.id, first + NEXT, first + last),
        )
    private val page = InfoPage(GROUP, dispatcher.id, first, "", emptyList(), entries, reveal)
    private val episode =
        EpisodePack(
            header.copy(episode = policy.evening),
            listOf(Op.Ask(ZERO), Op.Lock("", true)),
            listOf(ask),
            direction = papers(policy.evening, policy.hours) + listOfNotNull(policy.binding).associateBy { "choice.0" },
            infoPages = listOf(page),
        )
    private val title =
        TitlePack(
            manifest,
            cast,
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = directory,
        )
    private val registry = checkNotNull(Registry.build<String, ClockRenderer> { registerClock() }.getOrNull())
    private val time =
        VirtualDirector(
            { scope, clock ->
                val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = queue)
            },
            { it.state },
        )
    val session = time.director
    private var files = FileDirectory(emptyList(), emptyList())
    val inputs = mutableListOf<Input>()
    var loads = ZERO
        private set
    val results = mutableListOf<Boolean>()
    val info =
        ClockSource.Info(GROUP) {
            when (it) {
                dispatcher.id -> "Dispatch call opened"
                other.id -> "Nia · first shift"
                player.id -> "You · second shift"
                relief.id -> "Lin · relief shift"
                else -> error("Unknown member")
            }
        }

    private fun papers(
        evening: Int,
        hours: List<StoryClock>,
    ): Map<String, JsonObject> {
        if (evening == ONE) return records(hours)
        return records(hours).mapKeys { (key) -> key.replace(".", ".${header.season.value}.$ONE.") }
    }

    init {
        session.intent(Intent.SetPace(Pace.INSTANT))
        resume()
    }

    fun plugin() = clockSurface(session, title, episode)

    fun file(id: AssetId): ClockSource =
        ClockSource.File(title, id, { files }) {
            loads++
            episode
        }

    fun uncover() {
        files = FileDirectory(directory.folders, directory.files)
    }

    fun revoke() {
        files = FileDirectory(emptyList(), emptyList())
    }

    fun resume() {
        session.intent(Intent.Unlock())
        session.intent(Intent.Resume)
        drain()
    }

    fun open(
        source: ClockSource? = null,
        answers: ClockAnswers = ClockAnswers(),
    ): ClockQuestion? = prepare(source, answers).invoke()

    fun prepare(
        source: ClockSource?,
        answers: ClockAnswers,
    ): () -> ClockQuestion? {
        val owner = mount()
        owner.start()
        val host = checkNotNull(owner.present { if (it is Target.Time) answers.intervals else answers.rows })
        val request = ClockRequest(session, host, source, answers)
        return { runBlocking { checkNotNull(registry[CLOCK])(request) } }
    }

    fun mount() =
        checkNotNull(
            MountedTool.open(session, time.scope) { input, accepted ->
                results.add(accepted)
                if (accepted) inputs.add(input)
            },
        )

    fun drain() = time.advanceUntilIdle()

    fun assertOnly(input: Input) {
        drain()
        check(inputs.single() == input && session.state.value.lastRejection == null)
        val replay = Replayer.replay(episode, World.start(title, episode), Journal().append(input))
        check(replay is ReplayResult.Finished && replay.step.world.result != null)
        check(session.state.value.view.ended)
    }

    override fun close() {
        time.close()
    }

    private companion object {
        const val YEAR = 2024
        const val ENTRY = 3L
        const val MID = 16L
        const val LATER = 24L
        const val NEXT = 30L

        fun records(hours: List<StoryClock>): Map<String, JsonObject> =
            mapOf(
                "log.a" to
                    buildJsonObject {
                        put("id", "a")
                        putJsonArray("columns") { add(kotlinx.serialization.json.JsonPrimitive("Gate")) }
                        putJsonArray("rows") {
                            for (clock in hours) {
                                addJsonObject {
                                    put("time", clock.format())
                                    put("text", "Entry")
                                    val gate = if (clock == FROM) "West" else "East"
                                    putJsonArray("cells") { add(kotlinx.serialization.json.JsonPrimitive(gate)) }
                                }
                            }
                        }
                    },
                "doc.b" to
                    buildJsonObject {
                        put("id", "b")
                        putJsonArray("pages") {
                            add(kotlinx.serialization.json.JsonPrimitive("A\nB"))
                            add(kotlinx.serialization.json.JsonPrimitive("C"))
                        }
                    },
            )
    }
}
