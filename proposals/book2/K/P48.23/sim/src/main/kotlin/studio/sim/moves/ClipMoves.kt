package studio.sim.moves

import kotlin.random.Random
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target

/** One current choice on a validated clip. Null means incomplete coverage, never a terminal world. */
internal object ClipMoves {
    private const val MISSES = 3
    private const val LIMIT = 24

    // Witnesses in binding order. Resolve against all options, including their tolerances.
    fun plan(
        witnesses: List<Target>,
        frameCount: Int,
        seed: Int,
        visible: (Int) -> List<RegionId> = { emptyList() },
        resolve: (Target) -> Int?,
    ): List<Target>? {
        if (witnesses.size !in 1..(LIMIT - MISSES) || frameCount !in 1..90_000) return null
        val first = witnesses.first()
        val frames = 0 until frameCount
        for ((index, target) in witnesses.withIndex()) {
            val valid = when (target) {
                is Moment -> first is Moment && target.clip == first.clip && target.frame in frames
                is Stretch -> first is Stretch && target.clip == first.clip &&
                    target.from in frames && target.to in target.from until frameCount
                is RegionAt -> first is RegionAt && target.clip == first.clip && target.frame in frames &&
                    target.region.value.isNotBlank() && target.region in visible(target.frame)
                else -> false
            }
            if (!valid || resolve(target) != index) return null
        }
        val random = Random(seed)
        val offset = random.nextInt(frameCount)
        val wrong = linkedSetOf<Target>()
        // Rotate through every start frame. Sample one stretch end per start before trying both edges.
        fun consider(candidate: Target): Boolean {
            if (resolve(candidate) == null) wrong += candidate
            return wrong.size == MISSES
        }
        for (i in frames) {
            val at = (offset + i) % frameCount
            val enough = when (first) {
                is Moment -> consider(Moment(first.clip, at))
                is Stretch -> {
                    val to = random.nextInt(at, frameCount)
                    consider(Stretch(first.clip, at, to)) || consider(Stretch(first.clip, at, at)) ||
                        consider(Stretch(first.clip, at, frameCount - 1))
                }
                is RegionAt -> visible(at).any { id ->
                    id.value.isNotBlank() && consider(RegionAt(first.clip, at, id))
                }
                else -> return null
            }
            if (enough) return witnesses + wrong
        }
        if (first is Stretch) {
            // For a fixed start each option accepts one interval of ends. Equal hits cover the gap.
            fun search(at: Int, lo: Int, hi: Int, left: Int?, right: Int?): Boolean {
                if (hi - lo < 2 || (left != null && left == right)) return false
                val mid = (lo + hi) / 2
                val candidate = Stretch(first.clip, at, mid)
                val hit = resolve(candidate)
                if (hit == null) wrong += candidate
                return wrong.size == MISSES || search(at, lo, mid, left, hit) || search(at, mid, hi, hit, right)
            }
            // Only a short sample needs repair. Preserve the move order of every complete seeded plan.
            for (i in frames) {
                val at = (offset + i) % frameCount
                if (at + 1 >= frames.last) continue
                val left = resolve(Stretch(first.clip, at, at))
                val right = resolve(Stretch(first.clip, at, frames.last))
                if (search(at, at, frames.last, left, right)) return witnesses + wrong
            }
        }
        return null
    }
}
