package studio.engine.vm

import studio.script.model.ir.Grounds
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** The papers of an answer. One paper alone may come without its set. A declaration is not an answer. */
internal fun Target.papers(): Set<Target>? =
    when (this) {
        is Grounds -> null
        is SetOf -> items.takeIf { it.isNotEmpty() }
        else -> setOf(this)
    }

internal fun Grounds.accepts(submitted: Target): Boolean {
    val papers = submitted.papers() ?: return false
    if (legs.isEmpty()) return true
    val empty = firstEmpty(papers)
    return if (lacking == null) empty == null && foreign(papers) == null else empty == lacking
}

/** The first ground, in the writer's order, that none of [papers] holds. */
internal fun Grounds.firstEmpty(papers: Set<Target>): Int? =
    legs.indices.firstOrNull { leg -> papers.none(legs[leg]::isHeldBy) }

/** The first of [papers] that holds no ground at all. */
internal fun Grounds.foreign(papers: Set<Target>): Target? =
    papers.firstOrNull { paper -> legs.none { it.isHeldBy(paper) } }

private fun SetOf.isHeldBy(paper: Target): Boolean = items.any { it.matches(paper) }
