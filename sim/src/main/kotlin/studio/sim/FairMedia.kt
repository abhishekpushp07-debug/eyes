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

    @Suppress("UnusedParameter") // The campaign counts its runs.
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
        val hands = Hands(needs[index], shownBefore(index))
        val trace = VmRun(pack, title.manifest.vocab, hands::observe).play(World.start(title, pack, carry), policy, rng)
        hands.asked.forEach { asked.merge(it, ONCE, Int::plus) }
        (hands.asked - hands.held).forEach { missed.merge(it, ONCE, Int::plus) }
        return trace
    }

    /** A film keeps its message, and the message stays in its chat. So one that an earlier episode shows is still there. */
    private fun shownBefore(index: Int): Set<String> =
        needs
            .take(index)
            .flatten()
            .filter { it.beats.isNotEmpty() }
            .mapTo(mutableSetOf()) { it.item }

    /** One road through one episode. What comes into the hands while a question is still open is in time. */
    private class Hands(
        private val needs: List<MediaNeed>,
        private val before: Set<String>,
    ) {
        val asked = mutableSetOf<MediaNeed>()
        val held = mutableSetOf<MediaNeed>()
        private val shown = BitSet()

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
