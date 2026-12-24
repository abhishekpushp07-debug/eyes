package studio.sim

import studio.engine.world.Status
import studio.engine.world.World
import studio.script.compiler.check.SeasonRule

/** Each route observes the real carried world. Only the ordered campaign consumer merges failures. */
internal class SeasonRules(
    episode: Int,
    rules: List<SeasonRule>,
) {
    private val active = rules.withIndex().filter { it.value.episode == null || it.value.episode == episode }
    private val counts = IntArray(active.size)
    private val first = LongArray(active.size)

    val failures: Int get() = counts.sum()

    fun start(world: World): Route? = if (active.isEmpty()) null else Route(active).also { it.observe(world) }

    fun record(
        seed: Long,
        route: Route,
    ) {
        for (index in route.failed) {
            if (counts[index] == ZERO) first[index] = seed
            counts[index]++
        }
    }

    fun results(stops: Map<Stop, Int>): List<String> =
        active.mapIndexed { index, (number, rule) ->
            val kind =
                when (rule) {
                    is SeasonRule.PinBy -> "pin-by"
                    is SeasonRule.FlagImplies -> "flag-implies"
                    is SeasonRule.MeterRange -> "meter-range"
                }
            val status =
                when {
                    counts[index] > ZERO -> "failures ${counts[index]}, first seed ${first[index]}"
                    stops[Stop.ENDED] == null -> "no completed runs"
                    else -> "passed for ${stops[Stop.ENDED]} endings"
                }
            "Rule ${number.inc()} ($kind) $status"
        }

    /** A meter excursion is remembered even if the value recovers before the ending. */
    class Route(
        private val active: List<IndexedValue<SeasonRule>>,
    ) {
        val failed = mutableSetOf<Int>()

        fun observe(world: World) {
            val ended = world.status == Status.ENDED
            active.forEachIndexed { index, (_, rule) ->
                val violated =
                    when (rule) {
                        is SeasonRule.PinBy -> {
                            ended && rule.pin !in world.inventory
                        }

                        is SeasonRule.FlagImplies -> {
                            ended && rule.premise in world.flags && rule.consequence !in world.flags
                        }

                        is SeasonRule.MeterRange -> {
                            world.meters[rule.meter] !in rule.bounds
                        }
                    }
                if (violated) failed.add(index)
            }
        }
    }
}

private const val ZERO = 0
