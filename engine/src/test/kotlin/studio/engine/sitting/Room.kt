package studio.engine.sitting

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.sample
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Replayer
import studio.engine.vm.StoryRows
import studio.engine.vm.Vm
import studio.engine.vm.history
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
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
import studio.script.model.ir.PinDef
import studio.script.model.story.Clauses
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine
import kotlin.test.assertNotNull

internal val ash = ContactId("ash")
internal val nell = ContactId("nell")
internal val chair = ContactId("chair")
internal val kit = ContactId("kit")

/** An unknown number in his contacts, and Nell writing from a number he does not know. */
internal val caller = ContactId("caller")
internal val direct = ThreadId("nell")
internal val desk = ThreadId("desk")
internal val number = ThreadId("caller-line")
internal val second = ThreadId("second-line")

private const val DAY = "1 Mar 2028"
private const val FOLDER = "papers"
private const val EPISODE = 1

/** Two papers of two lines each. */
internal val register = AssetId("register")
internal val slip = AssetId("slip")
private val LINES = listOf("Opened at nine", "Closed at eight")
private val PAGES =
    buildJsonObject {
        put("template", "note")
        putJsonArray("pages") { add(LINES.joinToString("\n")) }
    }

internal fun at(
    time: String,
    day: String = DAY,
): StoryInstant =
    StoryInstant(
        checkNotNull(StoryDate.parse(day).getOrNull()),
        checkNotNull(StoryClock.parse(time).getOrNull()),
    )

internal fun says(
    who: ContactId,
    words: String,
    time: String? = null,
    day: String = DAY,
): Op.Say = Op.Say(who, Body.Text(words), time?.let { at(it, day) })

internal fun enter(thread: ThreadId): Op.Enter = Op.Enter(OpContext.InThread(thread))

internal fun line(pc: Int): StoryLine = StoryLine(SeasonId("s1"), EPISODE, pc)

/** What the script calls Nell while nobody is to know her. */
internal const val ALIAS: String = "The woman in grey"

/** The bench, the witness of the other side, and the player. */
internal fun sitting(
    from: Int,
    until: Int,
    moves: List<Sitting.Move> = emptyList(),
): Sitting =
    Sitting(
        name = "First sitting",
        kind = Sitting.Kind.HEARING,
        from = line(from),
        until = line(until),
        seats =
            listOf(
                Sitting.Seat(chair, "Chair", Sitting.Side.BENCH),
                Sitting.Seat(nell, "Witness", Sitting.Side.THEIRS, mark = "P-"),
                Sitting.Seat(ash, "Counsel", Sitting.Side.OURS, mark = "D-"),
            ),
        moves = moves,
        degrees = emptyList(),
    )

/** A small episode in dull names. The machine writes every row, so no test invents an order of its own. */
@Suppress("LongParameterList")
internal class Room(
    ops: List<Op>,
    questions: List<InteractionDef> = emptyList(),
    notes: Map<String, JsonObject> = emptyMap(),
    pins: Map<String, String> = emptyMap(),
    sittings: Map<String, Sitting> = emptyMap(),
    carry: Carry = Carry(),
    statements: Map<String, Statement> = emptyMap(),
    showActions: Boolean = true,
) {
    val title =
        sample().first.copy(
            cast =
                Cast(
                    listOf(
                        Contact(ash, "Ash", kind = ContactKind.ME),
                        Contact(nell, "Nell", aliases = listOf(ALIAS)),
                        Contact(chair, "Chair"),
                        Contact(kit, "Kit"),
                        Contact(caller, "+44 001", kind = ContactKind.UNKNOWN_NUMBER),
                    ),
                    listOf(
                        thread(direct, ThreadKind.CHAT, listOf(nell)),
                        thread(desk, ThreadKind.GROUP, listOf(nell, chair, caller)),
                        thread(number, ThreadKind.UNKNOWN_NUMBER, listOf(caller)),
                        thread(second, ThreadKind.UNKNOWN_NUMBER, listOf(nell)),
                    ),
                ),
            files =
                FileDirectory(
                    listOf(FileFolder(FOLDER, "Papers")),
                    listOf(
                        paper(register, "Register", FileVisibility.Always),
                        paper(slip, "Slip", FileVisibility.Always),
                    ),
                ),
        )
    val pack =
        EpisodePack(
            sample().second.header,
            ops,
            questions,
            pins = pins.keys.map { PinDef(PinId(it), "Pin $it", "") },
            direction =
                notes + sources(ops, pins) + listOf(register, slip).associate { "doc.${it.value}" to PAGES } +
                    (Sittings.TABLE.name to Sittings.TABLE.encode(sittings)) +
                    (Clauses.TABLE.name to Clauses.TABLE.encode(statements)),
        )
    private val start = World.start(title, pack, carry).run { if (showActions) this else copy(showActions = false) }
    private var journal = Journal()
    private val opening = Vm.run(pack, start)
    private val rows = StoryRows.Builder().record(opening)
    var world: World = opening.world
        private set

    fun play(input: Input) {
        val step = assertNotNull(Vm.apply(pack, world, input).getOrNull())
        journal = journal.append(input, world, step)
        rows.record(step)
        world = step.world
    }

    fun view(revealed: Int = world.seq): SittingView? = SittingBook(pack).open(frame(revealed), title.files)?.view

    /** The world as a restart finds it: nothing is left but the inputs. */
    fun rebuild() {
        world = Replayer.replay(pack, start, journal).step.world
    }

    /** The finished episode, as somebody finds it who opens it again later. */
    fun end(): RevealedWorld {
        val story = StoryRows.Builder()
        val last = assertNotNull(Replayer.history(pack, start, journal, story))
        return RevealedWorld(last, last.seq, pack, story.build())
    }

    fun frame(revealed: Int = world.seq): SessionState =
        SessionState(
            RevealedWorld(world, revealed, pack, rows.build()),
            DirectorState(revealed = revealed, locked = false),
            SessionStatus.PLAYING,
        )

    /** Where the writer cut each pin from: `message(thread, time, "words")`, beside the instruction that grants it. */
    private fun sources(
        ops: List<Op>,
        pins: Map<String, String>,
    ) = pins.entries.associate { (pin, source) ->
        "pin.${ops.indexOf(Op.Grant(PinId(pin)))}" to JsonObject(mapOf("source" to JsonPrimitive(source)))
    }

    private fun paper(
        id: AssetId,
        name: String,
        from: FileVisibility,
    ): FileDef {
        val header = sample().second.header
        val origin = FileOrigin(header.season, header.episode)
        val details = FileDetails(FOLDER, name, assertNotNull(StoryDate.parse(DAY).getOrNull()))
        return FileDef(id, details, FileContent.Document(id.value, origin, LINES.size), from)
    }

    private fun thread(
        id: ThreadId,
        kind: ThreadKind,
        others: List<ContactId>,
    ) = ThreadDef(id, id.value, kind, id.value, HOST, listOf(ash) + others)

    private companion object {
        val HOST =
            sample()
                .first.cast.threads
                .first()
                .host
    }
}
