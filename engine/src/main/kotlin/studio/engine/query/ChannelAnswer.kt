package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import studio.engine.phone.holds
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.ChannelWords

/** The words are bound once, and each answer names its way itself, so a sheet can never show a way that leads nowhere. */
internal fun SessionState.channel(): Watch.Channel? {
    val prompt = interaction?.takeIf { it.tool == "channel" } ?: return null
    val pack = view.pack ?: return null
    val words =
        ChannelWords.TABLE
            .of(pack)
            ?.words
            ?.get(prompt.index) ?: return null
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
        is Target.Thread -> view.holds(OpContext.InThread(way.id)) && writable(way.id)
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
