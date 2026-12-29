package studio.sim

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.report.MediaNeed
import studio.script.compiler.report.mediaNeeds
import studio.script.compiler.report.mediaShown
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import java.util.BitSet
import java.util.concurrent.ConcurrentHashMap

/**
 * Nobody may be asked about a room, an object or a film that was never in hand. The robot looks on every road, because a
 * branch can go round the very message that shows it.
 */
internal class FairMedia(
    private val title: TitlePack,
    private val episodes: List<LoweredEpisode>,
) {
    private val needs = episodes.map { it.pack.mediaNeeds() }
    private val shows = episodes.map { it.pack.mediaShown() }

    /** What each season has seen so far. A film keeps its message, so whoever saw it in Episode 1 has it in Episode 3. */
    private val seen = ConcurrentHashMap<Int, Set<String>>()
    private val asked = ConcurrentHashMap<MediaNeed, Int>()
    private val missed = ConcurrentHashMap<MediaNeed, Int>()

    fun unfair(
        runs: Int,
        seed: Long,
    ): List<String> {
        if (needs.all { it.isEmpty() }) return emptyList()
        Campaign(episodes.size, play = ::play).run(runs, seed)
        return episodes.flatMapIndexed { index, episode ->
            needs[index].filter(missed::containsKey).map { need ->
                val ask = episode.pack.ops.indexOfFirst { it is Op.Ask && it.interaction == need.question }
                "${episode.pack.address}:${episode.sources.refs[ask].line} asks about ${need.item}, and in " +
                    "${missed[need]} of ${asked[need]} seasons it was not there yet. Show it first."
            }
        }
    }

    private fun play(
        run: Int,
        episode: Int,
        previous: World?,
        policy: Policy<Input>,
        rng: Rng,
    ): RunTrace<World, Input> {
        val index = episode.dec()
        val pack = episodes[index].pack
        val carry = previous?.takeIf { it.episode.season == pack.header.season }?.result?.carry ?: Carry()
        val before = if (previous == null) emptySet() else seen[run].orEmpty()
        val hands = Hands(needs[index], before)
        val trace =
            VmRun(
                pack,
                title.manifest.vocab,
                observe = hands::observe,
            ).play(World.start(title, pack, carry), policy, rng)
        hands.asked.forEach { asked.merge(it, ONCE, Int::plus) }
        (hands.asked - hands.held).forEach { missed.merge(it, ONCE, Int::plus) }
        seen[run] = before + shows[index].filterValues { beats -> beats.any(hands.shown::get) }.keys
        return trace
    }

    /** One road through one episode. What comes into the hands while a question is still open is in time. */
    private class Hands(
        private val needs: List<MediaNeed>,
        private val before: Set<String>,
    ) {
        val asked = mutableSetOf<MediaNeed>()
        val held = mutableSetOf<MediaNeed>()
        val shown = BitSet()

        fun observe(step: Step) {
            step.visited.forEach(shown::set)
            val open = step.world.pending.optional + listOfNotNull((step.block as? Block.NeedsChoice)?.interaction)
            for (need in needs.filter { it.question in open }) {
                asked.add(need)
                if (need.isMet(step.world)) held.add(need)
            }
        }

        private fun MediaNeed.isMet(world: World): Boolean =
            if (pin != null) pin in world.inventory.pins else item in before || beats.any(shown::get)
    }
}

private const val ONCE = 1
