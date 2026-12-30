package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.phone.conversationsInHand
import studio.engine.phone.holds
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.story.DeviceNames
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchWay

/** Everything that was let into the player's account in this episode, his own and any other, in the order it came. */
internal fun Watching.devices(): PersistentList<Watch.Device> {
    val player = frame.view.raw.player
    return rules
        .filter { it.through == player && it.way != WatchWay.IN_HAND && isOnThisPhone(it) }
        .map(::window)
        .filter { it.opened != null }
        .sortedBy { it.opened }
        .mapNotNull(::device)
        .toPersistentList()
}

/** Every phone has an account of its own. A rule without a conversation goes for all of them. */
private fun Watching.isOnThisPhone(rule: WatchRule): Boolean =
    rule.threads.isEmpty() || rule.threads.any { frame.view.holds(OpContext.InThread(it)) }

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

/**
 * The last minute at which whoever holds it had this account before his eyes. He reads what comes to a window of his. A
 * device that reads nothing was in use when its holder last wrote. What anybody else writes says nothing about it.
 */
private fun Watching.lastActive(window: Window): StoryInstant? {
    val look = window.latest ?: return null
    val world = frame.view.raw
    val then = RevealedWorld(world, look.last)
    val rule = window.rule
    // The player holds this phone, so his own words say nothing of another.
    val holder = rule.reader.takeIf { it != world.player }
    val used =
        rule.threads.ifEmpty { frame.view.conversationsInHand.map { it.id } }.mapNotNull { thread ->
            then.items(OpContext.InThread(thread)).lastOrNull { rule.threads.isNotEmpty() || it.from(holder) }?.seq
        }
    val last = maxOf(look.first, used.maxOrNull() ?: START)
    return if (last > START) RevealedWorld(world, last).storyClock else null
}

private fun Item.from(person: ContactId?): Boolean =
    when (this) {
        is Item.Bubble -> from == person
        is Item.Deleted -> from == person
        else -> false
    }

/** Only while the story asks and only for a row that is open: the first answer after which this window is shut. */
private fun Watching.answerThatShuts(window: Window): Int? {
    if (!window.openAt(now)) return null
    return answersLeft().firstOrNull { it.value.shuts(window) }?.index
}

/** The answers that can still be given, with their numbers. Empty while the story does not ask. */
private fun Watching.answersLeft(): List<IndexedValue<OptionDef>> {
    val question = frame.interaction?.takeIf { frame.decisionContext != null } ?: return emptyList()
    val options =
        frame.view.pack
            ?.interactions
            ?.getOrNull(question.index)
            ?.options
            .orEmpty()
    val tried =
        frame.view.raw.pending
            .attempt(question.index)
            .tried
    return options.withIndex().filter { it.index !in tried }
}

/** Every open window counts, also one that has no row: an answer that shuts such a one has no place on the page. */
internal fun Watching.answeredByDevices(): Boolean {
    val rows = devices().mapNotNull { it.answer }.sorted()
    val open = rules.map(::window).filter { it.openAt(now) }
    val (shutting, leaving) = answersLeft().partition { answer -> open.any { answer.value.shuts(it) } }
    val each = shutting.all { answer -> open.singleOrNull { answer.value.shuts(it) } != null }
    return each && rows.isNotEmpty() && rows == shutting.map { it.index } && leaving.size <= ONE_WAY_TO_LEAVE
}

private fun OptionDef.shuts(window: Window): Boolean =
    window.rule.given
        ?.terms
        .orEmpty()
        .any { it.negated && it.flag in flags } ||
        outcome.any { it is Op.Sys && it.event.kind == CLOSED && it.event.fields["rule"] == window.rule.id }

private const val START = 0
private const val ONE_WAY_TO_LEAVE = 1
