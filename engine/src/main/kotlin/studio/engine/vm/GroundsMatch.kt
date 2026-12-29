package studio.engine.vm

import studio.script.model.ir.Grounds
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** What he laid. One paper alone may come without its set. A declaration cannot be submitted. */
internal fun Target.papers(): Set<Target>? =
    when (this) {
        is Grounds -> null
        is SetOf -> items
        else -> setOf(this)
    }

internal fun Grounds.accepts(submitted: Target): Boolean {
    val papers = submitted.papers() ?: return false
    if (legs.isEmpty()) return true
    val empty = firstEmpty(papers)
    return if (lacking == null) empty == null && foreign(papers) == null else empty == lacking
}

/** The first ground, in the writer's order, that too few of [papers] hold. */
internal fun Grounds.firstEmpty(papers: Set<Target>): Int? =
    legs.indices.firstOrNull { index -> legs[index].let { leg -> papers.count(leg::isHeldBy) < leg.enough } }

/** The first of [papers] that holds no ground at all. */
internal fun Grounds.foreign(papers: Set<Target>): Target? =
    papers.firstOrNull { paper -> legs.none { it.isHeldBy(paper) } }

/** What a case stands on is the riddle itself. It must never reach a public type. */
internal fun Target.isDeclaration(): Boolean = this is Grounds || (this is Target.Against && target is Grounds)

private fun SetOf.isHeldBy(paper: Target): Boolean = items.any { it.matches(paper) }
