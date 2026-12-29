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
import studio.engine.vm.Vm
import studio.engine.world.AttemptState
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
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.StoryLine
import kotlin.test.assertNotNull

internal val ash = ContactId("ash")
internal val nell = ContactId("nell")
internal val chair = ContactId("chair")

/** An unknown number in his contacts, and Nell writing from a number he does not know. */
internal val caller = ContactId("caller")
internal val direct = ThreadId("nell")
internal val desk = ThreadId("desk")
internal val number = ThreadId("caller-line")
internal val second = ThreadId("second-line")

private const val DAY = "1 Mar 2028"
private const val EPISODE = 1
private const val FOLDER = "papers"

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
internal class Room(
    ops: List<Op>,
    questions: List<InteractionDef> = emptyList(),
    notes: Map<String, JsonObject> = emptyMap(),
    pins: Map<String, String> = emptyMap(),
    sittings: Map<String, Sitting> = emptyMap(),
) {
    val title =
        sample().first.copy(
            cast =
                Cast(
                    listOf(
                        Contact(ash, "Ash", kind = ContactKind.ME),
                        Contact(nell, "Nell"),
                        Contact(chair, "Chair"),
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
            direction = notes + sources(ops, pins) + listOf(register, slip).associate { "doc.${it.value}" to PAGES },
            tables = mapOf("sittings" to Sittings.TABLE.encode(sittings)),
        )
    private val start = World.start(title, pack)
    private var journal = Journal()
    private val given = mutableMapOf<Int, List<Answered>>()
    var world: World = Vm.run(pack, start).world
        private set

    fun play(input: Input) {
        val step = assertNotNull(Vm.apply(pack, world, input).getOrNull())
        for ((ask, attempt) in step.world.pending.attempts) {
            val before = world.pending.attempt(ask)
            val timedOut = attempt.state == AttemptState.TIMED_OUT && before.state != attempt.state
            val option = (attempt.tried - before.tried).singleOrNull() ?: if (timedOut) TIME_OUT else continue
            val answer = Answered(option, (input as? Input.Submit)?.target, world.nextSeq, world.clock)
            given[ask] = answers(ask) + answer
        }
        journal = journal.append(input, world, step)
        world = step.world
    }

    /** What the machine will remember of every answer once it has a list of them. */
    fun answers(ask: Int): List<Answered> = given[ask].orEmpty()

    fun view(revealed: Int = world.seq): SittingView? =
        SittingBook(pack).open(frame(revealed), title.files, ::answers)?.view

    /** The world as a restart finds it: nothing is left but the inputs. */
    fun rebuild() {
        world = Replayer.replay(pack, start, journal).step.world
    }

    fun frame(revealed: Int = world.seq): SessionState =
        SessionState(
            RevealedWorld(world, revealed, pack),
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
        // An existing option, so that nobody comes to rely on this number.
        const val TIME_OUT = 0
        val HOST =
            sample()
                .first.cast.threads
                .first()
                .host
    }
}
