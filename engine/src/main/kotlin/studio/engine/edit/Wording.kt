package studio.engine.edit

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.search.shownText
import studio.engine.vm.contact
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ir.Body
import studio.script.model.ir.SysEvent
import studio.script.model.story.Edit
import studio.script.model.story.StoryLine

/**
 * A revealed line of a thread. [op] is what a row of a table calls it, or null for a line no row can name.
 * [seq] differs from the item's own where the lines of several episodes stand in one list.
 */
internal data class Line(
    val op: StoryLine?,
    val item: Item,
    val seq: Int = item.seq,
)

/** What a message says. No [text] means that it was taken down. [before] is what it said earlier, oldest first. */
internal data class Wording(
    val text: String?,
    val changedAt: StoryInstant?,
    val before: PersistentList<String>,
)

/**
 * The words of every message among the revealed [lines] of one thread, now and at every line before.
 * A line that is not revealed is not in [lines], so its words cannot get here.
 * An edit that no row binds looks no further back than [earliest].
 */
internal class Wordings(
    lines: List<Line>,
    edits: List<Edit>,
    private val cast: Cast,
    private val earliest: Int = Int.MIN_VALUE,
) {
    private val messages = linkedMapOf<Int, Message>()
    private val merged = mutableMapOf<Int, Message>()

    /** Sequences of the system lines that became part of a message. Every other one stays a line of its own. */
    val spent: Set<Int> get() = merged.keys

    /** Sequences of the messages that no longer say what they said at first. */
    val changed: Set<Int> get() = messages.filterValues { it.states.size > FIRST }.keys

    init {
        val bound = edits.associate { it.at to it.of }
        val placed = mutableMapOf<StoryLine, Message>()
        for ((op, item, seq) in lines) {
            if (item is Item.Bubble) {
                val message = Message(item, seq)
                messages[seq] = message
                if (op != null) placed[op] = message
            }
            if (item is Item.Pill) {
                val of = op?.let(bound::get)
                val message = if (of == null) lastBy(item.event) else placed[of]
                if (message?.change(item, seq) == true) merged[seq] = message
            }
        }
    }

    fun now(seq: Int): Wording? = messages[seq]?.now

    /** Whose message the line [seq] gave new words, or whom the line itself names. */
    fun writer(
        seq: Int,
        event: SysEvent,
    ): ContactId? = merged[seq]?.from ?: cast.contact(event)

    /** The message that the line [seq] changed. */
    fun behind(seq: Int): Int? = merged[seq]?.seq

    /** What message [seq] said when the line [moment] had just been revealed. A kept message holds these words. */
    fun asOf(
        seq: Int,
        moment: Int,
    ): Wording? = messages[seq]?.states?.lastOrNull { it.since <= moment }?.wording

    /**
     * The lines that gave message [seq] words, its own first. To keep what a message says now is to keep the last of them:
     * that pin holds these words, whatever happens to the message later.
     */
    fun sources(seq: Int): List<Int> =
        messages[seq]
            ?.states
            .orEmpty()
            .filter { it.wording.text != null }
            .map { it.since }

    /** The minutes at which message [seq] was changed, oldest first. A change without a minute is left out. */
    fun minutes(seq: Int): List<StoryInstant> = messages[seq]?.states.orEmpty().mapNotNull { it.wording.changedAt }

    /** Only new words find their message by its writer, and only plain text. A bare deletion names nobody and stays a line. */
    private fun lastBy(event: SysEvent): Message? {
        val writer = if (event.kind == Edit.EDITED) cast.contact(event) else null
        return messages.entries
            .lastOrNull { (seq, it) -> seq >= earliest && it.from == writer && it.plain && it.now.text != null }
            ?.value
    }

    private class State(
        val since: Int,
        val wording: Wording,
    )

    private class Message(
        item: Item.Bubble,
        val seq: Int,
    ) {
        val from = item.from
        val plain = item.body is Body.Text
        val states = mutableListOf(State(seq, Wording(item.body.shownText(), null, persistentListOf())))
        val now get() = states.last().wording

        /** False when [line] changes nothing. What was taken down stays down, whatever comes after it. */
        fun change(
            line: Item.Pill,
            seq: Int,
        ): Boolean {
            val edited = line.event.kind == Edit.EDITED && plain
            val words = line.event.fields[Edit.WORDS]?.takeIf { edited && it.isNotBlank() }
            if (words == null && line.event.kind != Edit.DELETED) return false
            val last = now
            if (last.text != null) {
                states.add(State(seq, Wording(words, line.at, last.before.adding(last.text))))
            }
            return true
        }
    }
}

private const val FIRST = 1
