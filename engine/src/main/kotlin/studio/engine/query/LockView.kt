package studio.engine.query

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.phone.Look
import studio.engine.phone.askedLock
import studio.engine.phone.belongsTo
import studio.engine.phone.looks
import studio.engine.phone.phone
import studio.engine.phone.triedAt
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.Target
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef
import studio.script.model.story.LockPad

/** A lock as a stranger sees it. Whoever draws it can learn how to type and what was wrong, never what is right. */
public data class LockView(
    val pad: LockPad,
    /** What stands behind it: a phone has a lock screen of its own, a folder or an album has only the pad. */
    val before: LockDef.Door,
    /** Story minutes that a wrong try takes. Zero where nobody counts them, as on the player's own phone. */
    val minutes: Int,
    /** The wrong codes of this lock, in the order in which they were tried. */
    val tried: PersistentSet<String>,
    /** How often the story itself has answered here. After each answer the next code begins on empty glass. */
    val answers: Int = NONE,
) {
    public val misses: Int get() = tried.size

    /** No code, not even a wrong one, belongs in a log. */
    override fun toString(): String = "LockView(kind=${pad.kind}, misses=$misses)"
}

/** Null unless the story waits in front of a lock and [frame] is still what the player sees. */
public fun TitleSession.lockView(frame: SessionState): LockView? =
    if (state.value === frame) frame.lockView(frame.looks) else null

internal fun SessionState.lockView(looks: List<Look>): LockView? {
    val lock = askedLock() ?: return null
    val index = interaction?.index ?: return null
    val counted =
        view.pack
            ?.let(ExamTable.TABLE::of)
            ?.of(phone)
            ?.minutes != null
    val tried = looks.filter { it.belongsTo(episode) }.mapNotNull { it.target.triedAt(lock) }
    return LockView(
        lock.pad.shown(),
        lock.before,
        if (counted) lock.minutes else NONE,
        tried.toPersistentSet(),
        view.raw.pending
            .attempt(index)
            .tries,
    )
}

/** A real phone never tells how many dots it waits for. What no screen gets, no screen can show. */
private fun LockPad.shown(): LockPad =
    if (kind == LockPad.Kind.PATTERN) LockPad(kind, LockPad.SHORTEST, marks) else this

/** The wrong tries outlive a killed app, and with them the way to the list of reasons. */
internal fun PersistentMap<Int, Int>.withTries(
    frame: SessionState,
    looks: List<Look>,
): PersistentMap<Int, Int> {
    val lock = frame.lockView(looks)?.takeIf { it.misses > NONE } ?: return this
    val question = frame.interaction?.index ?: return this
    return putting(question, (get(question) ?: NONE) + lock.misses)
}

/** The options below the pad name a reason, and choosing one types its code. */
internal fun SessionState.acceptsCode(target: Target): Boolean =
    target is Target.Text && askedLock()?.pad?.takes(target.folded) == true

private const val NONE = 0
