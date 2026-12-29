package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.director.Sleeper
import studio.engine.director.TimePolicy
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.RealtimeSpan
import studio.script.model.ir.Resolution
import studio.testkit.TimedState
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

private const val AT_ONCE = 0L

internal typealias ClockedSession = VirtualDirector<TitleSession, SessionState>

/** Two chats and one question that can run out. Everything a clock test needs, and no more. */
internal object ClockStory {
    const val QUESTION = 0
    const val NOW = 0
    const val LATE = 1
    private const val YEAR = 2031
    private const val MONTH = 3
    private const val DAY = 14
    private const val DAY_MINUTES = 1_440L
    val title = sample().first
    val me =
        title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    val chat = thread("nell")
    val otherChat = thread("sms-kit")
    val friend =
        title.cast.contacts
            .first { it.kind == ContactKind.PERSON }
            .id
    val flags = listOf(FlagId("IN_TIME"), FlagId("TOO_LATE"))
    val ask = Op.Ask(QUESTION)
    private val end = Op.Lock("End", true)

    private fun thread(id: String) =
        OpContext.InThread(
            title.cast.threads
                .first { it.id.value == id }
                .id,
        )

    private val day = StoryDate(YEAR, MONTH, DAY)

    /** Twenty minutes of an evening. With a cap of two minutes ten of them last sixty seconds. */
    fun clock(
        written: String,
        nextDay: Boolean = false,
    ): StoryInstant {
        val at = StoryInstant(day, checkNotNull(StoryClock.parse(written).getOrNull()))
        return if (nextDay) at + DAY_MINUTES else at
    }

    fun line(
        text: String,
        at: String? = null,
    ) = Op.Say(friend, Body.Text(text), at?.let(::clock))

    fun stretch(
        until: String,
        cap: Double?,
    ): JsonObject {
        val fields =
            buildJsonObject {
                put(RealtimeSpan.UNTIL, until)
                cap?.let { put(RealtimeSpan.CAP, it) }
            }
        return JsonObject(mapOf(RealtimeSpan.FIELD to fields))
    }

    fun seconds(
        deadline: Int?,
        onTimeout: Int? = LATE,
    ): JsonObject =
        JsonObject(
            buildMap {
                deadline?.let { put("deadline", JsonPrimitive(it)) }
                onTimeout?.let { put("onTimeout", JsonPrimitive(it)) }
            },
        )

    fun pack(
        ops: List<Op>,
        question: JsonObject = seconds(null),
        stage: Map<String, JsonObject> = emptyMap(),
        outcome: List<Op> = emptyList(),
    ): EpisodePack {
        val options = flags.map { OptionDef(it.value, flags = listOf(it), outcome = outcome) }
        val asked = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Now?", null, options)
        val direction = if (ask in ops) stage + ("choice.${ops.indexOf(ask)}" to question) else stage
        return EpisodePack(sample().second.header, ops + end, listOf(asked), direction = direction)
    }

    /** The first row opens the stretch at nine in the evening. */
    fun evening(
        rows: List<Op>,
        stretch: JsonObject,
        question: JsonObject = seconds(null),
        stage: Map<String, JsonObject> = emptyMap(),
    ): EpisodePack {
        val opening = listOf(Op.Enter(chat), line("Tonight.", "21:00"))
        return pack(opening + rows, question, stage + ("stage.${opening.lastIndex}" to stretch))
    }

    /** A slow phone wakes up [lateMs] after every wait. */
    fun session(
        pack: EpisodePack,
        lateMs: Long = AT_ONCE,
    ): ClockedSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, { delay(it + lateMs) }, dispatcher = dispatcher)
            },
            { it.state },
        ).also { it.advance(AT_ONCE) }
}

/** The director with the VM behind it. It plays an expiry at once, as the session does. */
@Suppress("LongParameterList") // Each test names the one or two that it is about.
internal class ClockedLoop(
    private val pack: EpisodePack,
    restored: DirectorSnapshot? = null,
    lateMs: Long = AT_ONCE,
    focus: OpContext = ClockStory.chat,
    recap: Boolean = false,
    lived: Set<Int> = emptySet(),
) : AutoCloseable {
    val expiries = mutableListOf<Long>()
    private var step = CheckedVm.run(pack, World.start(ClockStory.title, pack))
    val world: World get() = step.world
    private val time =
        VirtualDirector(
            { scope, clock ->
                val sleeper = Sleeper { delay(it + lateMs) }
                val expire = { index: Int -> expired(index) }
                RevealLoop(
                    scope,
                    ClockStory.title,
                    pack,
                    clock,
                    sleeper,
                    locked = false,
                    restored = restored,
                    expire = expire,
                    lived = lived,
                )
            },
            { it.state },
        )
    val loop: RevealLoop get() = time.director
    val screen: DirectorState get() = loop.state.value
    val history: List<TimedState<DirectorState>> get() = time.timeline()

    /** Every time below counts from the first row on the screen, where the stretch opens. */
    val start: Long get() = history.first { it.state.revealed > NONE }.atMs
    val nowMs: Long get() = time.nowMs - start

    init {
        loop.focus(focus)
        loop.beginStep(step, emptyMap(), recap, null)
        time.advance(AT_ONCE)
    }

    fun shownAt(seq: Int): Long = history.first { it.state.revealed >= seq }.atMs - start

    fun play(input: Input) {
        step = checkNotNull(CheckedVm.apply(pack, step.world, input).getOrNull())
        loop.onStep(step)
        time.advance(AT_ONCE)
    }

    /** To this millisecond of the stretch, everything due in it included. */
    fun to(ms: Long) {
        until("The first row never came") { screen.revealed > NONE }
        time.advance(ms - nowMs)
    }

    fun rest(ms: Long) = time.advance(ms)

    /** To the first moment in which the question stands on the screen. */
    fun asked(): ClockedLoop = also { until("Nothing was asked") { screen.deadline != null } }

    /** A story that never gets there fails. It does not hold the computer. */
    private fun until(
        complaint: String,
        reached: () -> Boolean,
    ) {
        repeat(PATIENCE) { if (!reached()) time.advance(TICK) }
        check(reached()) { complaint }
    }

    /** What is on the disk when the phone dies after this. */
    fun dies(play: ClockedLoop.() -> Unit = {}): DirectorSnapshot =
        use {
            play()
            val written = Json.encodeToString(DirectorSnapshot.serializer(), loop.snapshot())
            Json.decodeFromString(DirectorSnapshot.serializer(), written)
        }

    fun now(change: RevealLoop.() -> Unit) {
        loop.change()
        time.advance(AT_ONCE)
    }

    private fun expired(index: Int) {
        expiries += nowMs
        step = checkNotNull(CheckedVm.apply(pack, step.world, Input.Timeout(index)).getOrNull())
        loop.onStep(step)
    }

    override fun close() = time.close()

    private companion object {
        const val NONE = 0
        const val TICK = 1L
        const val PATIENCE = 60_000
    }
}

internal val ClockedSession.screen: DirectorState get() = director.state.value.director
internal val ClockedSession.inputs: List<Input> get() = director.journal.inputs.toList()

/** Send intents and let everything that is due in this very millisecond happen. */
internal fun ClockedSession.now(vararg intents: Intent) {
    intents.forEach(director::intent)
    advance(AT_ONCE)
}

/** Every deadline the screen was told about, in order. */
internal fun ClockedSession.deadlines(): List<TimePolicy.Deadline> =
    timeline()
        .map { it.state.director.deadline }
        .zipWithNext { old, new -> new.takeIf { it != old } }
        .filterNotNull()
