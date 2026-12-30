package studio.script.compiler.resolve

import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.model.MeterDef

public data class MeterDelta(
    val meterId: MeterId,
    val delta: Int,
)

public data class FlagRegistry(
    val flags: Map<FlagId, List<Appearance>>,
    val meters: Map<String, MeterDelta>,
    val uses: Map<FlagId, List<Appearance>>,
    val problems: List<Problem>,
) {
    public val unused: Set<FlagId> = flags.keys - uses.keys

    public companion object {
        public fun build(
            episodes: List<EpisodeAst>,
            meters: List<MeterDef>,
            nights: Map<FlagId, Appearance> = emptyMap(),
        ): FlagRegistry {
            val collector = FlagCollector(meters)
            for (episode in episodes.sortedBy { it.number }) {
                collector.known(nights.filterValues { it.episode < episode.number })
                collector.scan(episode)
            }
            return collector.summary()
        }
    }
}

private class FlagCollector(
    meters: List<MeterDef>,
) {
    private val controls =
        buildMap {
            for (meter in meters) {
                put(meter.up, MeterDelta(meter.id, UP))
                put(meter.down, MeterDelta(meter.id, DOWN))
            }
        }
    private val flags = mutableMapOf<FlagId, MutableList<Appearance>>()
    private val used = mutableMapOf<FlagId, MutableList<Appearance>>()
    private val changes = mutableMapOf<String, MeterDelta>()
    private val problems = mutableListOf<Problem>()

    /** Set by the questions that the earlier evenings ended with. */
    fun known(nights: Map<FlagId, Appearance>) {
        for ((flag, at) in nights) if (flag !in flags) flags[flag] = mutableListOf(at)
    }

    fun scan(episode: EpisodeAst) {
        // An assignment later in this same file is a branch-order error, checked separately.
        val choices = episode.items.filterIsInstance<Item.Choice>()
        for (choice in choices) {
            for (option in choice.options) record(option, episode.number)
        }
        for (branch in episode.items.filterIsInstance<Item.BranchOpen>()) {
            for (flag in branch.expr.flags) use(flag, Appearance(episode.number, branch.ref))
        }
    }

    private fun record(
        option: Option,
        episode: Int,
    ) {
        val at = Appearance(episode, option.ref)
        for (token in option.tokens) {
            val control = controls[token]
            if (control != null) {
                changes[token] = control
            } else {
                val result = FlagId.of(token)
                result.getOrNull()?.let { flags.getOrPut(it) { mutableListOf() }.add(at) }
                problems.addAll(result.problemsOrEmpty().map { it.copy(ref = option.ref) })
            }
        }
    }

    private fun use(
        id: FlagId,
        at: Appearance,
    ) {
        used.getOrPut(id) { mutableListOf() }.add(at)
        if (id !in flags) {
            problems.add(
                Problem(
                    ProblemCode.SEMANTIC_FLAG_NEVER_SET,
                    Severity.ERROR,
                    "No option sets $id in this or an earlier episode.",
                    at.ref,
                ),
            )
        }
    }

    fun summary(): FlagRegistry =
        FlagRegistry(
            flags.mapValues { it.value.toList() },
            changes.toMap(),
            used.mapValues { it.value.toList() },
            problems.toList(),
        )

    private companion object {
        const val UP = 1
        const val DOWN = -1
    }
}
