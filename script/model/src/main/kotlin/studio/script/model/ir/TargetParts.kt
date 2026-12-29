package studio.script.model.ir

/**
 * What a target holds inside. A form that holds others is named here once, and every check that asks
 * "is this already revealed" is to walk into it from here.
 */
public fun Target.parts(): List<Target> =
    when (this) {
        is Target.Against -> listOf(target)
        is Target.Sequence -> items
        is SetOf -> items.toList()
        is Grounds -> legs
        is Phrase -> listOf(of)
        is Details -> listOf(of)
        is ControlTarget -> listOfNotNull(on)
        else -> emptyList()
    }

/**
 * The same form around changed parts, or null as soon as one part has no counterpart.
 * This is how a declaration becomes a submission, so the open end of a sequence is closed.
 */
@Suppress("CyclomaticComplexMethod") // One arm for each form that holds others.
public fun Target.withParts(change: (Target) -> Target?): Target? =
    when (this) {
        is Target.Against -> change(target)?.let { Target.Against(claim, it) }
        is Target.Sequence -> items.each(change)?.let { Target.Sequence(it) }
        is SetOf -> items.each(change)?.let { SetOf(it.toSet()) }
        is Grounds -> laid(change)
        is Phrase -> change(of)?.let { copy(of = it) }
        is Details -> change(of)?.let(::Details)
        is ControlTarget -> if (on == null) this else change(on)?.let { copy(on = it) }
        else -> this
    }

private fun Collection<Target>.each(change: (Target) -> Target?): List<Target>? =
    mapNotNull(change).takeIf { it.size == size }
