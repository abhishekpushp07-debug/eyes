package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.DeadlineState
import studio.engine.director.DirectorState
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.FlagId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

private const val AT_ONCE = 0L

internal typealias ClockedSession = VirtualDirector<TitleSession, SessionState>

/** Two chats and one question that can run out. Everything a clock test needs, and no more. */
internal object ClockStory {
    const val QUESTION = 0
    const val NOW = 0
    const val LATE = 1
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

    fun line(text: String) = Op.Say(friend, Body.Text(text))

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
        question: JsonObject,
        stage: Map<String, JsonObject> = emptyMap(),
        outcome: List<Op> = emptyList(),
    ): EpisodePack {
        val options = flags.map { OptionDef(it.value, flags = listOf(it), outcome = outcome) }
        val asked = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Now?", null, options)
        val direction = stage + ("choice.${ops.indexOf(ask)}" to question)
        return EpisodePack(sample().second.header, ops + end, listOf(asked), direction = direction)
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

internal val ClockedSession.screen: DirectorState get() = director.state.value.director
internal val ClockedSession.inputs: List<Input> get() = director.journal.inputs.toList()

/** Send intents and let everything that is due in this very millisecond happen. */
internal fun ClockedSession.now(vararg intents: Intent) {
    intents.forEach(director::intent)
    advance(AT_ONCE)
}

/** Every deadline the screen was told about, in order. */
internal fun ClockedSession.deadlines(): List<DeadlineState> =
    timeline()
        .map { it.state.director.deadline }
        .zipWithNext { old, new -> new.takeIf { it != old } }
        .filterNotNull()
