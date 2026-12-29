package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.phone.conversationsInHand
import studio.kernel.StoryInstant
import studio.script.model.ThreadKind
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.story.DeviceNames
import studio.script.model.story.WatchWay

/** Everything that was let into the player's account in this episode, his own and any other, in the order it came. */
internal fun Watching.devices(): PersistentList<Watch.Device> {
    val player = frame.view.raw.player
    return rules
        .filter { it.through == player && it.way != WatchWay.IN_HAND }
        .map(::window)
        .filter { it.opened != null }
        .sortedBy { it.opened }
        .mapNotNull(::device)
        .toPersistentList()
}

/** A row for which the writer gave no name is no row. */
private fun Watching.device(window: Window): Watch.Device? {
    val name =
        frame.view.pack
            ?.let(DeviceNames.TABLE::of)
            ?.device
            ?.get(window.rule.id) ?: return null
    return Watch.Device(
        name = name.name,
        place = name.place.takeIf { it.isNotEmpty() },
        active = lastActive(window),
        app = window.rule.way == WatchWay.GRANTED,
        open = window.openAt(now),
        answer = answerThatShuts(window),
    )
}

/** The minute of the newest message that reached it. A device that reads nothing still receives what the account receives. */
private fun Watching.lastActive(window: Window): StoryInstant? {
    val look = window.latest ?: return null
    val world = frame.view.raw
    val then = RevealedWorld(world, look.last)
    val threads =
        window.rule.threads.ifEmpty {
            frame.view.conversationsInHand
                .filter { it.kind != ThreadKind.ARCHIVE }
                .map { it.id }
        }
    val newest = threads.maxOfOrNull { then.items(OpContext.InThread(it)).lastOrNull()?.seq ?: START } ?: START
    return RevealedWorld(world, maxOf(look.first, newest)).storyClock
}

/** Only while the story asks and only for a row that is open: the first answer after which this window is shut. */
private fun Watching.answerThatShuts(window: Window): Int? {
    val question = frame.interaction?.takeIf { frame.decisionContext != null && window.openAt(now) } ?: return null
    val options =
        frame.view.pack
            ?.interactions
            ?.getOrNull(question.index)
            ?.options ?: return null
    val tried =
        frame.view.raw.pending
            .attempt(question.index)
            .tried
    return options.indices.firstOrNull { it !in tried && options[it].shuts(window) }
}

private fun OptionDef.shuts(window: Window): Boolean =
    window.rule.given
        ?.terms
        .orEmpty()
        .any { it.negated && it.flag in flags } ||
        outcome.any { it is Op.Sys && it.event.kind == CLOSED && it.event.fields["rule"] == window.rule.id }

private const val START = 0
