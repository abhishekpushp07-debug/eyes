package studio.apps.calls

import studio.engine.director.DirectorMode
import studio.engine.director.TimePolicy
import studio.engine.query.OptionView
import studio.engine.query.callOptions
import studio.engine.query.callWords
import studio.engine.query.heldThings
import studio.engine.query.shownThings
import studio.engine.session.CallState
import studio.engine.session.SessionState
import studio.engine.session.call
import studio.engine.session.callScript
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.CallRole
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack

/** One line of a call. [name] is there when it is neither of the two who talk. */
internal data class Spoken(
    val seq: Int,
    val text: String,
    val voice: Voice,
    val name: String? = null,
) {
    enum class Voice { Hers, Mine, Room }
}

/** What the call waits for. */
internal sealed interface Turn {
    /** His own line, ready to be said. [after] is the last row before it. */
    data class Say(
        val after: Int,
        val text: String,
    ) : Turn

    /** [hangUp] is the option that a hand means when it presses End. */
    data class Choose(
        val question: Int,
        val options: List<OptionView>,
        val hangUp: OptionView? = null,
    ) : Turn

    /** The other end wants to see something that he has. */
    data class Show(
        val question: Int,
        val things: List<Thing>,
    ) : Turn

    /** The answer lies somewhere else in the phone. */
    data class Look(
        val question: Int,
    ) : Turn
}

/** A call that no longer rings here: the other end rings, somebody speaks, or it has just been closed. */
@Suppress("LongParameterList")
internal data class Talk(
    val caller: Caller,
    val phase: Phase,
    val words: List<Spoken> = emptyList(),
    val turn: Turn? = null,
    val time: TalkTime = TalkTime(),
    val answerIn: CallTime = CallTime(),
    val note: String? = null,
    val video: Boolean = false,
    /** Her line stays until he taps: he has switched the clocks off. */
    val untimed: Boolean = false,
) {
    enum class Phase { Calling, Open, Closed }
}

internal fun SessionState.talk(title: TitlePack): Talk? {
    val now = call
    val who =
        when (now) {
            is CallState.Dialing -> now.with
            is CallState.Connected -> now.with
            is CallState.Ended -> now.with
            is CallState.Ringing, CallState.Idle -> null
        }
    val caller = title.caller(title.cast.contacts.firstOrNull { it.id == who } ?: return null)
    return when (now) {
        is CallState.Connected -> {
            val time = TalkTime.of(now, stands = director.mode == DirectorMode.PAUSED)
            Talk(
                caller,
                Talk.Phase.Open,
                spoken(title, now.with),
                turn(title, now.with),
                time,
                callTime(),
                video = callScript?.video != null,
                untimed = director.timePolicy == TimePolicy.Untimed && now.speaking != null,
            )
        }

        is CallState.Ended -> {
            val time = TalkTime.still(now.durationSec)
            Talk(caller, Talk.Phase.Closed, spoken(title, now.with), time = time, note = now.note)
        }

        else -> {
            Talk(caller, Talk.Phase.Calling, video = (now as? CallState.Dialing)?.video == true)
        }
    }
}

private fun SessionState.turn(
    title: TitlePack,
    with: ContactId,
): Turn? {
    val lines = title.cast.threads.filter { it.kind == ThreadKind.CALL && it.members.singleOrNull() == with }
    val ready = director.ready?.takeIf { say -> lines.any { say.context == OpContext.InThread(it.id) } }
    if (ready != null) return Turn.Say(director.revealed, ready.text)
    val asked = interaction ?: return null
    if (asked.tool != null) return Turn.Look(asked.index)
    if (asked.present == Presentation.PROOF) return Turn.Show(asked.index, things())
    if (asked.options.isEmpty()) return Turn.Look(asked.index)
    return Turn.Choose(asked.index, asked.options, callOptions(CallRole.Decline).firstOrNull())
}

private fun SessionState.things(): List<Thing> {
    val shown = shownThings()
    return heldThings().map { (pin, name) -> Thing(pin, name, pin in shown) }
}

private fun SessionState.spoken(
    title: TitlePack,
    with: ContactId,
): List<Spoken> =
    callWords().mapNotNull { item ->
        when (item) {
            is Item.Bubble -> (item.body as? Body.Text)?.let { title.voice(item, it.text, with) }
            is Item.Narration -> Spoken(item.seq, item.beats.joinToString(" "), Spoken.Voice.Room)
            else -> null
        }
    }

private fun TitlePack.voice(
    item: Item.Bubble,
    text: String,
    with: ContactId,
): Spoken {
    val speaker = cast.contacts.firstOrNull { it.id == item.from }
    return when {
        speaker?.kind == ContactKind.ME -> Spoken(item.seq, text, Spoken.Voice.Mine)
        item.from == with -> Spoken(item.seq, text, Spoken.Voice.Hers)
        else -> Spoken(item.seq, text, Spoken.Voice.Hers, speaker?.name)
    }
}
