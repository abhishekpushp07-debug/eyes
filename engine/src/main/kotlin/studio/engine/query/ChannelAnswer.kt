package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.choiceDirection
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

internal fun TitleSession.channel(frame: SessionState): Watch.Channel? =
    if (state.value ===
        frame
    ) {
        frame.asked()
    } else {
        null
    }

/** The words are bound once, and each answer names its way itself, so a sheet can never show a way that is no answer. */
private fun SessionState.asked(): Watch.Channel? {
    val prompt = interaction?.takeIf { it.tool == "channel" } ?: return null
    val pack = view.pack ?: return null
    val words = (pack.choiceDirection(prompt.index)?.get("words") as? JsonPrimitive)?.contentOrNull ?: return null
    val tried =
        view.raw.pending
            .attempt(prompt.index)
            .tried
    val ways =
        pack.interactions[prompt.index]
            .options
            .filterIndexed { index, _ -> index !in tried }
            .flatMap { it.targets }
            .filter(::reaches)
    return Watch.Channel(prompt.index, words, ways.toPersistentList())
}

/** To a person's face, or into a conversation in which the player can write. */
private fun SessionState.reaches(way: Target): Boolean =
    when (way) {
        is ContactTarget -> true
        is Target.Thread -> writable(way.id)
        else -> false
    }

/** A first message can begin a chat, but nobody writes to a group or an unsaved number that he has never seen. */
private fun SessionState.writable(id: ThreadId): Boolean =
    when (
        view.raw.cast.threads
            .firstOrNull { it.id == id }
            ?.kind
    ) {
        ThreadKind.CHAT, ThreadKind.SMS -> true
        ThreadKind.GROUP, ThreadKind.UNKNOWN_NUMBER -> view.items(OpContext.InThread(id)).isNotEmpty()
        else -> false
    }
