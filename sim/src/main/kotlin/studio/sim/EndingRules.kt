package studio.sim

import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.script.compiler.check.SimulationRule
import studio.script.compiler.check.SimulationRules
import java.nio.file.Path

internal sealed interface EndingRule {
    fun violated(
        episode: Int,
        seen: Set<FlagId>,
        active: Set<FlagId>,
    ): Boolean

    class ExactlyOneOf(
        val at: Int,
        flags: Set<FlagId>,
    ) : EndingRule {
        private val required = flags.toSet()

        init {
            require(at > ZERO && required.isNotEmpty())
        }

        /** Kotlin preserves declaration order when copying the parsed flag list to a set. */
        fun counts(frequencies: Map<FlagId, Int>): List<Int> = required.map { frequencies[it] ?: ZERO }

        override fun violated(
            episode: Int,
            seen: Set<FlagId>,
            active: Set<FlagId>,
        ): Boolean = episode == at && required.count { it in active } != ONE
    }

    class NeverTogether(
        private val first: FlagId,
        private val second: FlagId,
    ) : EndingRule {
        init {
            require(first != second)
        }

        override fun violated(
            episode: Int,
            seen: Set<FlagId>,
            active: Set<FlagId>,
        ): Boolean = first in active && second in active
    }

    class AlwaysBy(
        val at: Int,
        private val flag: FlagId,
    ) : EndingRule {
        init {
            require(at > ZERO)
        }

        override fun violated(
            episode: Int,
            seen: Set<FlagId>,
            active: Set<FlagId>,
        ): Boolean = episode == at && flag !in active && flag !in seen
    }
}

internal data class RuleFailure(
    val seed: Long,
    val episode: Int,
    val ruleIndex: Int,
)

internal object EndingRules {
    fun read(file: Path): Outcome<List<EndingRule>> = SimulationRules.read(file).map(::from)

    fun from(rules: List<SimulationRule>): List<EndingRule> =
        rules.map { rule ->
            when (rule) {
                is SimulationRule.ExactlyOneOf -> EndingRule.ExactlyOneOf(rule.episode, rule.flags)
                is SimulationRule.NeverTogether -> EndingRule.NeverTogether(rule.first, rule.second)
                is SimulationRule.AlwaysBy -> EndingRule.AlwaysBy(rule.episode, rule.flag)
            }
        }

    /** Check simultaneous flags on accepted steps, even when they change again before an episode boundary. */
    fun during(
        seed: Long,
        episode: Int,
        active: Set<FlagId>,
        rules: List<EndingRule>,
    ): List<RuleFailure> =
        buildList {
            rules.forEachIndexed { index, rule ->
                if (rule is EndingRule.NeverTogether && rule.violated(episode, emptySet(), active)) {
                    add(RuleFailure(seed, episode, index))
                }
            }
        }

    fun check(
        seed: Long,
        endings: List<Set<FlagId>>,
        rules: List<EndingRule>,
    ): List<RuleFailure> =
        buildList {
            val seen = mutableSetOf<FlagId>()
            endings.forEachIndexed { index, active ->
                val episode = index + ONE
                rules.forEachIndexed { position, rule ->
                    if (rule.violated(episode, seen, active)) add(RuleFailure(seed, episode, position))
                }
                seen.addAll(active)
            }
        }
}

private const val ONE = 1
private const val ZERO = 0
