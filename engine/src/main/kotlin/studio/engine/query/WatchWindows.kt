package studio.engine.query

import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.groupContact
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.WatchRule

/** The first row that came with this answer, or after it when it wrote none. Null while it was not given. */
internal fun RevealedWorld.answeredAt(answer: Input.Choose): Int? {
    val (question, option) = answer
    if (option !in raw.pending.attempt(question).tried) return null
    val asked = pack?.ops?.indexOfFirst { it is Op.Ask && it.interaction == question } ?: return null
    val since = playedAt(asked) ?: return null
    return (since..revealed).firstOrNull { answerOf(it) == answer } ?: playedAt(asked.inc())
}

/** One published frame and the rows of its episode. All of [Watch] is computed from these two. */
internal class Watching(
    val frame: SessionState,
    val rules: List<WatchRule>,
) {
    val now: Int = frame.view.revealed

    fun windows(thread: ThreadId): List<Window> = rules.filter { thread in it.threads }.map(::window)

    /** A border counts from the moment its item is on the screen, a flag from the answer that set it. */
    fun window(rule: WatchRule): Window {
        val terms = rule.given?.terms.orEmpty()
        val (without, with) = terms.map { it.negated to frame.view.setAt(it.flag) }.partition { it.first }
        return Window(
            rule,
            spans(rule),
            after = with.maxOfOrNull { it.second ?: NEVER } ?: START,
            until = without.minOfOrNull { it.second ?: NEVER } ?: NEVER,
        )
    }

    /** Ops and pills turn the same switch. What closes on an item wins over what opens on it. */
    private fun spans(rule: WatchRule): List<IntRange> {
        val opened =
            listOf(if (rule.from == BEFORE_EPISODE) START else frame.view.playedAt(rule.from)) + rule.turns(OPENED)
        val closed = listOf(rule.until?.let(frame.view::playedAt)) + rule.turns(CLOSED)
        val turns = opened.filterNotNull().map { it to true } + closed.filterNotNull().map { it to false }
        var since: Int? = null
        return buildList {
            for ((seq, opens) in turns.sortedBy { it.first }) {
                if (opens) {
                    since = since ?: seq
                } else {
                    since?.let { add(it until seq) }
                    since = null
                }
            }
            since?.let { add(it..now) }
        }
    }

    private fun WatchRule.turns(kind: String): List<Int> =
        frame.view
            .pills(kind)
            .filter { it.event.fields["rule"] == id }
            .map { it.seq }
}

/** Is [person] in the conversation itself by now? In a group people come and go, and only what was shown counts. */
internal fun Watching.member(
    person: ContactId,
    thread: ThreadId,
): Boolean {
    val home =
        frame.view.raw.cast.threads
            .firstOrNull { it.id == thread }
    val inside = home != null && person in home.members
    if (home?.kind != ThreadKind.GROUP) return inside
    return doors(thread).fold(inside) { was, pill ->
        if (names(pill.event, person)) {
            groupTurns.getValue(pill.event.kind)
        } else {
            was &&
                pill.event.kind != FOUNDED
        }
    }
}

/** Has the player ever seen [person] in this conversation? Whoever is gone was there. */
internal fun Watching.met(
    person: ContactId,
    thread: ThreadId,
): Boolean = member(person, thread) || doors(thread).any { names(it.event, person) }

/** Everything that was shown of coming and going in a conversation. */
private fun Watching.doors(thread: ThreadId): List<Item.Pill> =
    groupTurns.keys
        .flatMap(frame.view::pills)
        .sortedBy { it.seq }
        .filter { frame.view.row(OpContext.InThread(thread), it.seq) != null }

private fun Watching.names(
    event: SysEvent,
    person: ContactId,
): Boolean {
    val fields = event.fields
    val one = fields["target"] ?: fields["who"] ?: fields["member"] ?: fields["contact"]
    val labels = fields["members"]?.split(',').orEmpty() + listOfNotNull(one)
    return labels.any { label ->
        frame.view.raw.cast
            .groupContact(label)
            ?.id == person
    }
}

private const val FOUNDED = "group.created"

/** Is the person who is named inside from then on? A founding also puts everybody out who is not named. */
private val groupTurns =
    mapOf(
        FOUNDED to true,
        "group.added" to true,
        "group.joined" to true,
        "group.removed" to false,
        "group.left" to false,
    )

/** When one row was open, counted in items. Moment `n` is the time between item `n` and the next. */
internal class Window(
    val rule: WatchRule,
    private val spans: List<IntRange>,
    private val after: Int,
    private val until: Int,
) {
    // The answer that shuts him out comes within a moment: until then he was looking. A cut carried in leaves no moment.
    private val looks =
        if (until ==
            START
        ) {
            emptyList()
        } else {
            spans.map { maxOf(it.first, after)..minOf(it.last, until) }.filterNot { it.isEmpty() }
        }

    val opened: Int? get() = looks.firstOrNull()?.first

    /** The last stretch in which he could look, up to now. */
    val latest: IntRange? get() = looks.lastOrNull()

    /** He could look, and scroll up as far as he liked. */
    val scrolls: Boolean get() = rule.past && looks.isNotEmpty()

    fun openAt(moment: Int): Boolean = moment < until && looks.any { moment in it }

    /**
     * He had it before his eyes when it came or, where he can scroll up, later. Nobody knows when a message was deleted,
     * so one that he could only have scrolled to counts as gone.
     */
    fun read(item: Item): Boolean {
        if (item.seq > after && item.seq <= until && spans.any { item.seq in it }) return true
        return rule.past && item.seq <= (latest?.last ?: return false) && !item.deleted
    }
}

internal val Item.deleted: Boolean
    get() = this is Item.Deleted || (this is Item.Pill && event.kind == "msg.deleted")

private const val OPENED = "watch.opened"
internal const val CLOSED = "watch.closed"
private const val START = 0
private const val NEVER = Int.MAX_VALUE
