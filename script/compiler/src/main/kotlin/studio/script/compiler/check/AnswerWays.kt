package studio.script.compiler.check

import studio.script.model.ir.Grounds
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/**
 * The ways to give this answer, each with all it wants. A set that wants only some of its things is met by any so many of
 * them. A case wants so many papers of each ground; one that lacks a ground wants the grounds before it, by other papers.
 */
internal fun Target.ways(): List<List<Target>> =
    when {
        this is Target.Against -> target.ways()
        this is Grounds -> legs.take(lacking ?: legs.size).held(lacking?.let(legs::get)?.items.orEmpty())
        this is SetOf && enough < items.size && items.size <= MANY -> items.toList().some(enough)
        else -> listOf(listOf(this))
    }

private fun List<SetOf>.held(without: Set<Target>): List<List<Target>> =
    fold(listOf(emptyList())) { all, ground ->
        val papers = (ground.items - without).toList()
        val some = if (papers.size <= MANY) papers.some(ground.enough) else listOf(papers)
        all.flatMap { held -> some.map { held + it } }
    }

private fun List<Target>.some(count: Int): List<List<Target>> =
    if (count == NONE) {
        listOf(emptyList())
    } else {
        flatMapIndexed { at, one -> drop(at.inc()).some(count.dec()).map { listOf(one) + it } }
    }

private const val NONE = 0

/** With more things than these a set has too many ways, and all of them are asked for. */
private const val MANY = 8
