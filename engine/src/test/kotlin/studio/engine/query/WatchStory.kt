package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.json.JsonObject
import studio.engine.CheckedVm
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.director.PresenceTrack
import studio.engine.director.RevealedWorld
import studio.engine.laidOut
import studio.engine.sample
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.StoryRows
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SayMeta
import studio.script.model.ir.SysEvent
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.LedgerTable
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchWay

internal val PLAYER = ContactId("reader")
internal val ONA = ContactId("ona")
internal val TOVE = ContactId("tove")
internal val RASK = ContactId("rask")
internal val STRANGER = ContactId("stranger")

internal val ONA_CHAT = ThreadId("ona")
internal val TOVE_CHAT = ThreadId("tove")
internal val CLUB = ThreadId("club")
internal val ONA_SMS = ThreadId("sms-ona")
internal val OLD_CHAT = ThreadId("old-ona")
internal val UNKNOWN = ThreadId("unknown")

private val chatApp = AppId("chat")

internal val watchCast =
    Cast(
        listOf(
            Contact(PLAYER, "Player", kind = ContactKind.ME),
            Contact(ONA, "Ona"),
            Contact(TOVE, "Tove"),
            Contact(RASK, "Rask"),
            Contact(STRANGER, "+00 100", kind = ContactKind.UNKNOWN_NUMBER),
        ),
        listOf(
            chat(ONA_CHAT, ThreadKind.CHAT, listOf(ONA)),
            chat(TOVE_CHAT, ThreadKind.CHAT, listOf(TOVE)),
            chat(CLUB, ThreadKind.GROUP, listOf(ONA, TOVE)),
            chat(ONA_SMS, ThreadKind.SMS, listOf(ONA)),
            chat(OLD_CHAT, ThreadKind.ARCHIVE, listOf(ONA)),
            chat(UNKNOWN, ThreadKind.CHAT, listOf(STRANGER)),
        ),
    )

private fun chat(
    id: ThreadId,
    kind: ThreadKind,
    others: List<ContactId>,
) = ThreadDef(id, id.value, kind, id.value, chatApp, listOf(PLAYER) + others)

/** A few conversations played through the real machine. Any item can be asked for as the last one on the screen. */
@Suppress("LongParameterList") // What a story needs, and most need only the first two.
internal class WatchStory(
    private val rules: List<WatchRule>,
    ops: List<Op>,
    interactions: List<InteractionDef> = emptyList(),
    private val carried: Set<FlagId> = emptySet(),
    direction: Map<String, JsonObject> = emptyMap(),
    pins: List<PinDef> = emptyList(),
    tables: Map<String, JsonObject> = emptyMap(),
    elsewhere: List<ThreadId> = emptyList(),
) {
    private val mini = sample()
    private val told =
        mini.first.copy(cast = watchCast) to EpisodePack(
            mini.second.header,
            ops + Op.Lock("End", true),
            interactions,
            emptyList(),
            pins,
            direction = direction,
            tables = tables,
        )
    private val title = told.laidOut(elsewhere).first
    val pack = told.laidOut(elsewhere).second
    val steps = mutableListOf<Step>()
    private val inputs = mutableListOf<Input>()
    private val fold = StoryRows.Builder()
    private var order = StoryRows.EMPTY
    private val rows = mutableListOf<Emit.ItemAdded>()
    val world: World get() = steps.last().world
    val block: Block get() = steps.last().block
    val waitsForSend: Boolean get() = block == Block.NeedsSend

    init {
        add(CheckedVm.run(pack, World.start(title, pack, Carry(flags = carried.toPersistentSet()))))
    }

    private fun add(step: Step) {
        steps.add(step)
        order = fold.record(step).build()
        step.emits.filterIsInstanceTo(rows)
    }

    fun play(vararg next: Input): WatchStory {
        for (input in next) {
            inputs.add(input)
            add(checkNotNull(CheckedVm.apply(pack, world, input).getOrNull()) { "Refused: $input" })
        }
        return this
    }

    /** The same journal from the first op, as after a restore. */
    fun replayed(): WatchStory =
        WatchStory(
            rules,
            pack.ops.dropLast(ENDING),
            pack.interactions,
            carried,
            pack.direction,
        ).play(*inputs.toTypedArray())

    /** The frame in which item [through] was the last one shown. The machine is always as far ahead as it got. */
    fun frame(
        through: Int = world.seq,
        change: (DirectorState) -> DirectorState = { it },
    ): SessionState {
        val track = PresenceTrack(watchCast, PacingMath(PacingProfile(), watchCast), lingerMs = NO_WAIT)
        for (row in rows) if (row.item.seq <= through) track.reveal(row.context, row.item, Pace.INSTANT)
        val screen =
            DirectorState(DirectorMode.IDLE, revealed = through, locked = false, presence = track.states)
        return SessionState(RevealedWorld(world, through, pack, order), change(screen), SessionStatus.PLAYING)
    }

    /** The last frame with other rows in one conversation, for what the machine of the test never does itself. */
    fun rows(
        thread: ThreadId,
        change: (List<Item>) -> List<Item>,
    ): SessionState {
        val chat = world.threads.getValue(thread)
        val rows = chat.copy(items = change(chat.items).toPersistentList())
        val next = world.copy(threads = world.threads.putting(thread, rows))
        return frame().copy(view = RevealedWorld(next, world.seq, pack, order))
    }

    fun deleting(
        thread: ThreadId,
        seq: Int,
    ): Watching =
        of(rows(thread) { items -> items.map { if (it is Item.Bubble && it.seq == seq) Item.Deleted(it) else it } })

    fun at(
        through: Int = world.seq,
        change: (DirectorState) -> DirectorState = { it },
    ): Watching = Watching(frame(through, change), rules)

    fun of(frame: SessionState): Watching = Watching(frame, rules)

    fun ledger(
        table: LedgerTable,
        through: Int = world.seq,
    ): Ledger = Ledger(frame(through), table)
}

internal fun inThread(id: ThreadId): Op = Op.Enter(OpContext.InThread(id))

internal fun say(
    from: ContactId,
    text: String = "Hello",
    at: StoryInstant? = null,
    meta: SayMeta = SayMeta(),
): Op = Op.Say(from, Body.Text(text), at, meta)

internal fun pill(
    kind: String,
    vararg fields: Pair<String, String>,
): Op.Sys = Op.Sys(SysEvent(kind, fields.toMap()))

internal fun flags(raw: String): FlagExpr = checkNotNull(FlagExpr.parse(raw).getOrNull())

@Suppress("LongParameterList")
internal fun rule(
    id: String = "lamp",
    reader: ContactId = RASK,
    through: ContactId = ONA,
    threads: List<ThreadId> = listOf(ONA_CHAT),
    way: WatchWay = WatchWay.LINKED,
    from: Int = BEFORE_EPISODE,
    until: Int? = null,
    given: String? = null,
    past: Boolean = false,
): WatchRule = WatchRule(id, reader, through, threads, way, from, until, given?.let(::flags), past)

/** Each option sets one flag. Without a line of the player's own the answer leaves its mark as an item. */
internal fun question(
    vararg options: Pair<String, List<Op>>,
    resolve: Resolution = Resolution.COMMIT,
    present: Presentation = Presentation.CARD,
    tool: String? = null,
): InteractionDef =
    InteractionDef(
        present,
        tool,
        resolve,
        "What now?",
        null,
        options.map { (flag, lines) ->
            val spoken = (lines.firstOrNull() as? Op.Say)?.takeIf { it.from == PLAYER }?.body as? Body.Text
            OptionDef(flag, spoken?.text, ChoiceResult.RIGHT, flags = listOf(FlagId(flag)), outcome = lines)
        },
    )

private const val ENDING = 1
private const val NO_WAIT = 0L
